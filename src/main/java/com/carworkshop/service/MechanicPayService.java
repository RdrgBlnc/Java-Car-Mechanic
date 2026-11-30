package com.carworkshop.service;

import com.carworkshop.dto.response.MechanicPayResponse;
import com.carworkshop.dto.response.MechanicPayStatementResponse;
import com.carworkshop.dto.response.MechanicPayTotalResponse;
import com.carworkshop.dto.response.MechanicShareResponse;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.OrderNotEligibleForPaymentException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.Invoice;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.PaymentRuleSetting;
import com.carworkshop.model.RepairJob;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.WorkLog;
import com.carworkshop.model.enums.PaymentRuleType;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.InvoiceRepository;
import com.carworkshop.repository.PaymentRuleSettingRepository;
import com.carworkshop.repository.RepairOrderRepository;
import com.carworkshop.security.AccessPolicy;
import com.carworkshop.service.pricing.PaymentRule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * F7 mechanic pay.
 *
 * <ul>
 *   <li><b>Eligible orders</b>: only orders that are completed <b>and</b> invoiced (status INVOICED or
 *       CLOSED, with an invoice). Anything else throws {@link OrderNotEligibleForPaymentException} (422).</li>
 *   <li><b>Eligible amount</b>: the labour on the invoice (hours x rate, frozen when the invoice was
 *       issued). Spare parts are not the mechanics' work, so they are not paid on.</li>
 *   <li><b>Rule</b>: the configured {@link PaymentRule} (percentage or fixed fee) gives the pay for the whole
 *       order. Finance changes it; every change is audited.</li>
 *   <li><b>Shared orders</b>: the order's pay is split by each mechanic's share of the logged hours.
 *       Shares are rounded down to the cent and the cents left over go to the mechanics with most hours,
 *       so the shares always add up exactly to the order's pay.</li>
 * </ul>
 * Calculating pay only reads data; nothing is stored, so it is not audited.
 */
@Service
@Transactional(readOnly = true)
public class MechanicPayService {

    static final String ENTITY_TYPE = "PaymentRule";
    static final String RULE_ID = "MECHANIC-PAY";
    private static final BigDecimal CENT = new BigDecimal("0.01");
    private static final Set<RepairOrderStatus> INVOICED_STATUSES =
            EnumSet.of(RepairOrderStatus.INVOICED, RepairOrderStatus.CLOSED);
    private static final Logger log = LoggerFactory.getLogger(MechanicPayService.class);

    private final RepairOrderService repairOrderService;
    private final RepairOrderRepository repairOrderRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRuleSettingRepository ruleRepository;
    private final AccessPolicy accessPolicy;
    private final AuditService auditService;
    private final Clock clock;
    private final PaymentRuleType defaultType;
    private final BigDecimal defaultValue;

    public MechanicPayService(RepairOrderService repairOrderService, RepairOrderRepository repairOrderRepository,
                              InvoiceRepository invoiceRepository, PaymentRuleSettingRepository ruleRepository,
                              AccessPolicy accessPolicy, AuditService auditService, Clock clock,
                              @Value("${workshop.mechanic-pay.rule-type:PERCENTAGE}") PaymentRuleType defaultType,
                              @Value("${workshop.mechanic-pay.rule-value:60.00}") BigDecimal defaultValue) {
        this.repairOrderService = repairOrderService;
        this.repairOrderRepository = repairOrderRepository;
        this.invoiceRepository = invoiceRepository;
        this.ruleRepository = ruleRepository;
        this.accessPolicy = accessPolicy;
        this.auditService = auditService;
        this.clock = clock;
        defaultType.toRule(defaultValue); // a wrong default stops the application at start-up
        this.defaultType = defaultType;
        this.defaultValue = defaultValue;
    }

    // ---------- The rule ----------

    /** The configured rule, or the default from application.properties (not saved) when nobody changed it. */
    public PaymentRuleSetting getCurrentRule() {
        return ruleRepository.findFirstByOrderByIdAsc()
                .orElseGet(() -> new PaymentRuleSetting(defaultType, defaultValue, now(), AuditService.SYSTEM_USER));
    }

    /** FINANCE or ADMIN. An invalid value (negative, above 100%) throws InvalidPaymentRuleException (400). */
    @Transactional
    public PaymentRuleSetting changeRule(PaymentRuleType type, BigDecimal value) {
        AppUser user = accessPolicy.requireAnyRole(UserRole.FINANCE, UserRole.ADMIN);
        PaymentRuleSetting setting = getCurrentRule();
        String before = setting.describe();
        setting.change(type, value, now(), user.getUsername());
        PaymentRuleSetting saved = ruleRepository.save(setting);
        auditService.recordFieldChange(ENTITY_TYPE, RULE_ID, "rule", before, saved.describe(), user.getUsername())
                .ifPresent(entry -> log.info("Mechanic payment rule changed by {}: {} -> {}",
                        user.getUsername(), before, saved.describe()));
        return saved;
    }

    // ---------- Pay ----------

    /** Pay for one order, split between its mechanics. FINANCE or ADMIN. */
    public MechanicPayResponse calculateForOrder(String orderCode) {
        accessPolicy.requireAnyRole(UserRole.FINANCE, UserRole.ADMIN);
        RepairOrder order = repairOrderService.getOrder(orderCode);
        Invoice invoice = requireEligible(order);
        return payFor(order, invoice, getCurrentRule().toRule());
    }

    /**
     * Pay worksheet for the orders completed between {@code from} and {@code to} (both included; default:
     * this month so far), optionally for one mechanic. FINANCE and ADMIN see everybody; a MECHANIC only
     * sees their own pay.
     */
    public MechanicPayStatementResponse statement(LocalDate from, LocalDate to, String mechanicCode) {
        AppUser user = accessPolicy.requireAnyRole(UserRole.FINANCE, UserRole.ADMIN, UserRole.MECHANIC);
        String mechanicFilter = normalizeCode(mechanicCode);
        if (user.getRole() == UserRole.MECHANIC) {
            String own = accessPolicy.requireCurrentMechanic().getCode();
            if (mechanicFilter != null && !mechanicFilter.equals(own)) {
                throw new UnauthorizedActionException("Mechanics can only see their own pay");
            }
            mechanicFilter = own;
        }
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start = from != null ? from : end.withDayOfMonth(1);
        if (start.isAfter(end)) {
            throw new InvalidRequestException("The 'from' date must not be after the 'to' date");
        }

        PaymentRuleSetting setting = getCurrentRule();
        PaymentRule rule = setting.toRule();
        List<RepairOrder> orders = repairOrderRepository.findByStatusInAndCompletedAtBetweenOrderByCompletedAtAsc(
                INVOICED_STATUSES, start.atStartOfDay(), end.atTime(LocalTime.MAX));

        List<MechanicPayResponse> lines = new ArrayList<>();
        for (RepairOrder order : orders) {
            Invoice invoice = invoiceRepository.findByRepairOrder_Id(order.getId()).orElse(null);
            if (invoice == null || order.getTotalHours().signum() == 0) {
                log.warn("Repair order {} is {} but has no invoice or no hours: left out of mechanic pay",
                        order.getCode(), order.getStatus());
                continue;
            }
            MechanicPayResponse pay = payFor(order, invoice, rule);
            if (mechanicFilter != null) {
                pay = onlyMechanic(pay, mechanicFilter);
                if (pay == null) {
                    continue;
                }
            }
            lines.add(pay);
        }
        List<MechanicPayTotalResponse> totals = totalsByMechanic(lines);
        BigDecimal totalPay = totals.stream().map(MechanicPayTotalResponse::pay)
                .reduce(CostCalculator.ZERO, BigDecimal::add);
        return new MechanicPayStatementResponse(start, end, setting.describe(), lines, totals, totalPay);
    }

    /** Completed and invoiced, with an invoice and logged hours; otherwise 422 with the reason. */
    Invoice requireEligible(RepairOrder order) {
        RepairOrderStatus status = order.getStatus();
        if (status == RepairOrderStatus.COMPLETED) {
            throw new OrderNotEligibleForPaymentException(order.getCode(), "it is COMPLETED but not invoiced yet");
        }
        if (!INVOICED_STATUSES.contains(status)) {
            throw new OrderNotEligibleForPaymentException(order.getCode(),
                    "it is " + status + "; only completed and invoiced orders are paid");
        }
        Invoice invoice = invoiceRepository.findByRepairOrder_Id(order.getId())
                .orElseThrow(() -> new OrderNotEligibleForPaymentException(order.getCode(), "it has no invoice"));
        if (order.getTotalHours().signum() == 0) {
            throw new OrderNotEligibleForPaymentException(order.getCode(), "no hours were logged on it");
        }
        return invoice;
    }

    private MechanicPayResponse payFor(RepairOrder order, Invoice invoice, PaymentRule rule) {
        BigDecimal eligible = invoice.getLabourAmount();
        BigDecimal orderPay = rule.calculate(eligible);
        List<MechanicShareResponse> shares = splitByHours(orderPay, hoursByMechanic(order));
        return new MechanicPayResponse(order.getCode(), invoice.getCode(), order.getCompletedAt(), eligible,
                rule.describe(), order.getTotalHours(), orderPay, shares);
    }

    /** Hours per mechanic over all jobs of the order, keeping the Mechanic for its name. */
    private static Map<Mechanic, BigDecimal> hoursByMechanic(RepairOrder order) {
        Map<String, Mechanic> mechanics = new LinkedHashMap<>();
        Map<Mechanic, BigDecimal> hours = new LinkedHashMap<>();
        for (RepairJob job : order.getJobs()) {
            for (WorkLog log : job.getWorkLogs()) {
                Mechanic mechanic = mechanics.computeIfAbsent(log.getMechanic().getCode(), code -> log.getMechanic());
                hours.merge(mechanic, log.getHours(), BigDecimal::add);
            }
        }
        return hours;
    }

    /**
     * Splits {@code pay} by hours. Each share is rounded down to the cent; the cents left over (fewer than
     * the number of mechanics) go one by one to the mechanics with most hours (then by code), so the
     * shares add up to exactly {@code pay}. Result: most hours first.
     */
    static List<MechanicShareResponse> splitByHours(BigDecimal pay, Map<Mechanic, BigDecimal> hoursByMechanic) {
        BigDecimal totalHours = hoursByMechanic.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalHours.signum() <= 0) {
            throw new IllegalArgumentException("Cannot split pay without logged hours");
        }
        List<Map.Entry<Mechanic, BigDecimal>> entries = new ArrayList<>(hoursByMechanic.entrySet());
        entries.sort(Comparator.comparing((Map.Entry<Mechanic, BigDecimal> e) -> e.getValue()).reversed()
                .thenComparing(e -> e.getKey().getCode()));

        List<BigDecimal> shares = new ArrayList<>();
        BigDecimal distributed = BigDecimal.ZERO;
        for (Map.Entry<Mechanic, BigDecimal> entry : entries) {
            BigDecimal share = pay.multiply(entry.getValue()).divide(totalHours, 2, RoundingMode.DOWN);
            shares.add(share);
            distributed = distributed.add(share);
        }
        int centsLeft = pay.subtract(distributed).divide(CENT, 0, RoundingMode.UNNECESSARY).intValueExact();
        for (int i = 0; i < centsLeft; i++) {
            shares.set(i, shares.get(i).add(CENT));
        }

        List<MechanicShareResponse> result = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            Mechanic mechanic = entries.get(i).getKey();
            result.add(new MechanicShareResponse(mechanic.getCode(), mechanic.getFullName(),
                    entries.get(i).getValue().setScale(2, RoundingMode.HALF_UP), shares.get(i)));
        }
        return result;
    }

    /** The same order line with only that mechanic's share, or null when they did not work on it. */
    private static MechanicPayResponse onlyMechanic(MechanicPayResponse pay, String mechanicCode) {
        List<MechanicShareResponse> own = pay.shares().stream()
                .filter(share -> share.mechanicCode().equals(mechanicCode))
                .toList();
        if (own.isEmpty()) {
            return null;
        }
        return new MechanicPayResponse(pay.orderCode(), pay.invoiceCode(), pay.completedAt(), pay.eligibleAmount(),
                pay.rule(), pay.totalHours(), pay.orderPay(), own);
    }

    private static List<MechanicPayTotalResponse> totalsByMechanic(List<MechanicPayResponse> lines) {
        Map<String, MechanicPayTotalResponse> totals = new LinkedHashMap<>();
        for (MechanicPayResponse line : lines) {
            for (MechanicShareResponse share : line.shares()) {
                totals.merge(share.mechanicCode(),
                        new MechanicPayTotalResponse(share.mechanicCode(), share.mechanicName(), 1,
                                share.hours(), share.pay()),
                        (a, b) -> new MechanicPayTotalResponse(a.mechanicCode(), a.mechanicName(),
                                a.orders() + b.orders(), a.hours().add(b.hours()), a.pay().add(b.pay())));
            }
        }
        return totals.values().stream()
                .sorted(Comparator.comparing(MechanicPayTotalResponse::mechanicCode))
                .toList();
    }

    private static String normalizeCode(String code) {
        return (code == null || code.isBlank()) ? null : code.trim().toUpperCase(Locale.ROOT);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
