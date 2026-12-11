package com.carworkshop.service;

import com.carworkshop.dto.response.CostSummaryResponse;
import com.carworkshop.model.Invoice;
import com.carworkshop.model.PartUsage;
import com.carworkshop.model.Quote;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.QuoteStatus;
import com.carworkshop.repository.InvoiceRepository;
import com.carworkshop.repository.PartUsageRepository;
import com.carworkshop.repository.QuoteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * F6 estimate vs actual for one repair order (read-only). Any signed-in user may read it.
 * The calculations themselves are in {@link CostCalculator}.
 */
@Service
@Transactional(readOnly = true)
public class CostService {

    private static final Logger log = LoggerFactory.getLogger(CostService.class);

    private final RepairOrderService repairOrderService;
    private final PartUsageRepository partUsageRepository;
    private final QuoteRepository quoteRepository;
    private final InvoiceRepository invoiceRepository;
    private final CostCalculator calculator;

    public CostService(RepairOrderService repairOrderService, PartUsageRepository partUsageRepository,
                       QuoteRepository quoteRepository, InvoiceRepository invoiceRepository,
                       CostCalculator calculator) {
        this.repairOrderService = repairOrderService;
        this.partUsageRepository = partUsageRepository;
        this.quoteRepository = quoteRepository;
        this.invoiceRepository = invoiceRepository;
        this.calculator = calculator;
    }

    public CostSummaryResponse summarize(String orderCode) {
        return summarize(repairOrderService.getOrder(orderCode));
    }

    public CostSummaryResponse summarize(RepairOrder order) {
        List<PartUsage> usages = partUsageRepository.findByJob_RepairOrder_IdOrderByIdAsc(order.getId());
        Optional<Quote> approved = approvedQuote(order);
        Optional<Invoice> invoice = invoiceRepository.findByRepairOrder_Id(order.getId());

        BigDecimal estimatedLabour = calculator.estimatedLabour(order);
        BigDecimal estimatedParts = calculator.estimatedParts(usages);
        BigDecimal actualLabour = calculator.actualLabour(order);
        BigDecimal actualParts = calculator.actualParts(usages);
        BigDecimal actualTotal = actualLabour.add(actualParts);

        BigDecimal quoted = approved.map(Quote::getTotalAmount).orElse(null);
        BigDecimal difference = quoted == null ? null : actualTotal.subtract(quoted);
        BigDecimal remaining = quoted == null ? null : quoted.subtract(actualTotal);
        boolean overQuote = difference != null && difference.signum() > 0;
        String warning = quoted == null
                ? "No approved quote yet: there is no budget to compare the costs with"
                : (overQuote ? overQuoteMessage(order.getCode(), quoted, actualTotal) : null);

        return new CostSummaryResponse(order.getCode(), order.getStatus(),
                estimatedLabour, estimatedParts, estimatedLabour.add(estimatedParts),
                approved.map(Quote::getCode).orElse(null), quoted,
                actualLabour, actualParts, actualTotal, difference, remaining, overQuote, warning,
                invoice.map(Invoice::getCode).orElse(null),
                invoice.map(Invoice::getTotalAmount).orElse(null),
                invoice.map(Invoice::getPaidAmount).orElse(null),
                invoice.map(Invoice::getOutstandingAmount).orElse(null));
    }

    /** The warning to show after a change, when the actual cost is now above the approved quote. */
    public Optional<String> overQuoteWarning(RepairOrder order) {
        Optional<Quote> approved = approvedQuote(order);
        if (approved.isEmpty()) {
            return Optional.empty();
        }
        List<PartUsage> usages = partUsageRepository.findByJob_RepairOrder_IdOrderByIdAsc(order.getId());
        BigDecimal actual = calculator.actualTotal(order, usages);
        BigDecimal quoted = approved.get().getTotalAmount();
        if (actual.compareTo(quoted) <= 0) {
            return Optional.empty();
        }
        String message = overQuoteMessage(order.getCode(), quoted, actual);
        log.warn(message);
        return Optional.of(message);
    }

    static String overQuoteMessage(String orderCode, BigDecimal quoted, BigDecimal actual) {
        return "Repair order " + orderCode + ": actual cost " + actual.toPlainString()
                + " EUR is above the approved quote of " + quoted.toPlainString() + " EUR by "
                + actual.subtract(quoted).toPlainString() + " EUR. The customer must accept the difference"
                + " before the invoice is issued.";
    }

    private Optional<Quote> approvedQuote(RepairOrder order) {
        return quoteRepository.findFirstByRepairOrder_IdAndStatus(order.getId(), QuoteStatus.APPROVED);
    }
}
