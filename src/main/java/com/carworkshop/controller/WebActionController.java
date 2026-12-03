package com.carworkshop.controller;

import com.carworkshop.dto.request.AppointmentRequest;
import com.carworkshop.dto.request.CustomerRequest;
import com.carworkshop.dto.request.MechanicRequest;
import com.carworkshop.dto.request.PartUsageRequest;
import com.carworkshop.dto.request.PaymentRequest;
import com.carworkshop.dto.request.RepairJobRequest;
import com.carworkshop.dto.request.RepairOrderRequest;
import com.carworkshop.dto.request.SparePartRequest;
import com.carworkshop.dto.request.VehicleRequest;
import com.carworkshop.dto.request.WorkLogRequest;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.WorkshopException;
import com.carworkshop.model.Appointment;
import com.carworkshop.model.Customer;
import com.carworkshop.model.Invoice;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.Payment;
import com.carworkshop.model.Quote;
import com.carworkshop.model.RepairJob;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.SparePart;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.WorkLog;
import com.carworkshop.model.enums.AppointmentType;
import com.carworkshop.model.enums.PaymentMethod;
import com.carworkshop.model.enums.PaymentRuleType;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.security.UserContext;
import com.carworkshop.service.AppointmentService;
import com.carworkshop.service.CustomerService;
import com.carworkshop.service.InvoiceService;
import com.carworkshop.service.MechanicPayService;
import com.carworkshop.service.MechanicService;
import com.carworkshop.service.PartUsageService;
import com.carworkshop.service.PaymentService;
import com.carworkshop.service.QuoteService;
import com.carworkshop.service.RepairOrderService;
import com.carworkshop.service.SparePartService;
import com.carworkshop.service.VehicleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.format.DateTimeFormatter;
import java.util.function.Supplier;

import static com.carworkshop.controller.WebForms.checked;
import static com.carworkshop.controller.WebForms.date;
import static com.carworkshop.controller.WebForms.dateTime;
import static com.carworkshop.controller.WebForms.decimal;
import static com.carworkshop.controller.WebForms.enumValue;
import static com.carworkshop.controller.WebForms.integer;
import static com.carworkshop.controller.WebForms.safeReturnPath;
import static com.carworkshop.controller.WebForms.text;

/**
 * The forms of the web pages (create and change data). Every form calls the same service method as the
 * matching REST endpoint, so roles, locks, validation and audit work exactly the same way.
 *
 * Pattern: Post/Redirect/Get. A form always answers with a redirect; the result is shown on the next
 * page as a green message, or a red one with the reason when a business rule says no.
 * The current user is the one signed in on {@code /login} (see {@link WebLoginController}).
 */
@Controller
public class WebActionController {

    private static final Logger log = LoggerFactory.getLogger(WebActionController.class);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ISO_LOCAL_DATE;

    private final CustomerService customerService;
    private final VehicleService vehicleService;
    private final AppointmentService appointmentService;
    private final MechanicService mechanicService;
    private final RepairOrderService repairOrderService;
    private final PartUsageService partUsageService;
    private final SparePartService sparePartService;
    private final QuoteService quoteService;
    private final InvoiceService invoiceService;
    private final PaymentService paymentService;
    private final MechanicPayService mechanicPayService;
    private final UserContext userContext;
    private final WebForms forms;

    public WebActionController(CustomerService customerService, VehicleService vehicleService,
                               AppointmentService appointmentService, MechanicService mechanicService,
                               RepairOrderService repairOrderService, PartUsageService partUsageService,
                               SparePartService sparePartService, QuoteService quoteService,
                               InvoiceService invoiceService, PaymentService paymentService,
                               MechanicPayService mechanicPayService, UserContext userContext, WebForms forms) {
        this.customerService = customerService;
        this.vehicleService = vehicleService;
        this.appointmentService = appointmentService;
        this.mechanicService = mechanicService;
        this.repairOrderService = repairOrderService;
        this.partUsageService = partUsageService;
        this.sparePartService = sparePartService;
        this.quoteService = quoteService;
        this.invoiceService = invoiceService;
        this.paymentService = paymentService;
        this.mechanicPayService = mechanicPayService;
        this.userContext = userContext;
        this.forms = forms;
    }

    // ---------- Customers and vehicles (F1) ----------

    @PostMapping("/customers")
    public String registerCustomer(@RequestParam(required = false) String firstName,
                                   @RequestParam(required = false) String lastName,
                                   @RequestParam(required = false) String phone,
                                   @RequestParam(required = false) String email,
                                   @RequestParam(required = false) String address,
                                   @RequestParam(required = false) String notes,
                                   RedirectAttributes redirect) {
        return attempt(redirect, "/customers", () -> {
            CustomerRequest request = forms.validate(new CustomerRequest(text(firstName), text(lastName),
                    text(phone), text(email), text(address), text(notes)));
            Customer customer = customerService.registerCustomer(request, user());
            redirect.addFlashAttribute("message", "Customer " + customer.getCode() + " "
                    + customer.getFullName() + " registered");
            return "/customers/" + customer.getCode();
        });
    }

    @PostMapping("/customers/{code}/vehicles")
    public String registerVehicle(@PathVariable String code,
                                  @RequestParam(required = false) String licensePlate,
                                  @RequestParam(required = false) String brand,
                                  @RequestParam(required = false) String model,
                                  @RequestParam(required = false) String manufactureYear,
                                  @RequestParam(required = false) String mileageKm,
                                  @RequestParam(required = false) String vin,
                                  RedirectAttributes redirect) {
        String page = "/customers/" + code;
        return attempt(redirect, page, () -> {
            VehicleRequest request = forms.validate(new VehicleRequest(text(licensePlate), text(brand), text(model),
                    integer(manufactureYear, "Manufacture year"), integer(mileageKm, "Mileage"), text(vin)));
            Vehicle vehicle = vehicleService.registerVehicle(code, request, user());
            redirect.addFlashAttribute("message", "Vehicle " + vehicle.getCode() + " ("
                    + vehicle.getLicensePlate() + ") added");
            return page;
        });
    }

    // ---------- Appointments (F3) ----------

    /** The customer is the owner of the chosen vehicle, so the form only asks for the vehicle. */
    @PostMapping("/appointments")
    public String bookAppointment(@RequestParam(required = false) String vehicleCode,
                                  @RequestParam(required = false) String mechanicCode,
                                  @RequestParam(required = false) String startTime,
                                  @RequestParam(required = false) String durationMinutes,
                                  @RequestParam(required = false) String type,
                                  @RequestParam(required = false) String notes,
                                  RedirectAttributes redirect) {
        return attempt(redirect, "/appointments", () -> {
            String vehicle = text(vehicleCode);
            if (vehicle == null) {
                throw new InvalidRequestException("Choose a vehicle");
            }
            String customerCode = vehicleService.getVehicle(vehicle).getCustomer().getCode();
            AppointmentRequest request = forms.validate(new AppointmentRequest(customerCode, vehicle,
                    text(mechanicCode), dateTime(startTime, "Start time"),
                    integer(durationMinutes, "Duration"), enumValue(AppointmentType.class, type, "Type"),
                    text(notes)));
            Appointment appointment = appointmentService.bookAppointment(request, user());
            redirect.addFlashAttribute("message", "Appointment " + appointment.getCode() + " booked for "
                    + appointment.getCustomer().getFullName());
            return "/appointments?date=" + appointment.getStartTime().toLocalDate().format(DAY);
        });
    }

    /** confirm, cancel, complete or missed. */
    @PostMapping("/appointments/{code}/{action}")
    public String changeAppointment(@PathVariable String code, @PathVariable String action,
                                    @RequestParam(required = false) String back, RedirectAttributes redirect) {
        String page = safeReturnPath(back, "/appointments");
        return attempt(redirect, page, () -> {
            Appointment appointment = switch (action) {
                case "confirm" -> appointmentService.confirm(code, user());
                case "cancel" -> appointmentService.cancel(code, user());
                case "complete" -> appointmentService.complete(code, user());
                case "missed" -> appointmentService.markMissed(code, user());
                default -> throw new InvalidRequestException("Unknown appointment action '" + action + "'");
            };
            redirect.addFlashAttribute("message", "Appointment " + appointment.getCode() + " is now "
                    + appointment.getStatus());
            return page;
        });
    }

    // ---------- Mechanics ----------

    @PostMapping("/mechanics")
    public String registerMechanic(@RequestParam(required = false) String firstName,
                                   @RequestParam(required = false) String lastName,
                                   @RequestParam(required = false) String specialty,
                                   @RequestParam(required = false) String hourlyRate,
                                   RedirectAttributes redirect) {
        return attempt(redirect, "/mechanics", () -> {
            MechanicRequest request = forms.validate(new MechanicRequest(text(firstName), text(lastName),
                    enumValue(Specialty.class, specialty, "Specialty"), decimal(hourlyRate, "Hourly rate")));
            Mechanic mechanic = mechanicService.registerMechanic(request, user());
            redirect.addFlashAttribute("message", "Mechanic " + mechanic.getCode() + " "
                    + mechanic.getFullName() + " registered");
            return "/mechanics";
        });
    }

    @PostMapping("/mechanics/{code}/rate")
    public String changeHourlyRate(@PathVariable String code, @RequestParam(required = false) String hourlyRate,
                                   RedirectAttributes redirect) {
        return attempt(redirect, "/mechanics", () -> {
            Mechanic mechanic = mechanicService.changeHourlyRate(code, decimal(hourlyRate, "Hourly rate"), user());
            redirect.addFlashAttribute("message", "Hourly rate of " + mechanic.getFullName() + " is now "
                    + mechanic.getHourlyRate() + " EUR");
            return "/mechanics";
        });
    }

    // ---------- Repair orders, jobs and hours (F2) ----------

    @PostMapping("/repair-orders")
    public String openOrder(@RequestParam(required = false) String vehicleCode,
                            @RequestParam(required = false) String problemDescription,
                            @RequestParam(required = false) String appointmentCode,
                            @RequestParam(required = false) String back,
                            RedirectAttributes redirect) {
        return attempt(redirect, safeReturnPath(back, "/repair-orders"), () -> {
            RepairOrderRequest request = forms.validate(new RepairOrderRequest(text(vehicleCode),
                    text(problemDescription), text(appointmentCode)));
            RepairOrder order = repairOrderService.openOrder(request);
            redirect.addFlashAttribute("message", "Repair order " + order.getCode() + " opened");
            return orderPage(order.getCode());
        });
    }

    @PostMapping("/repair-orders/{code}/status")
    public String changeOrderStatus(@PathVariable String code, @RequestParam(required = false) String status,
                                    RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            RepairOrderStatus target = enumValue(RepairOrderStatus.class, status, "Status");
            RepairOrder order = repairOrderService.changeStatus(code, target);
            redirect.addFlashAttribute("message", "Repair order " + code + " is now " + order.getStatus());
            return orderPage(code);
        });
    }

    @PostMapping("/repair-orders/{code}/lock")
    public String lockOrder(@PathVariable String code, RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            repairOrderService.lockOrder(code);
            redirect.addFlashAttribute("message", "You are editing " + code
                    + ": other users can only read it until you release it or the lock expires");
            return orderPage(code);
        });
    }

    @PostMapping("/repair-orders/{code}/unlock")
    public String unlockOrder(@PathVariable String code, RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            repairOrderService.unlockOrder(code);
            redirect.addFlashAttribute("message", "Lock on " + code + " released");
            return orderPage(code);
        });
    }

    @PostMapping("/repair-orders/{code}/jobs")
    public String addJob(@PathVariable String code,
                         @RequestParam(required = false) String type,
                         @RequestParam(required = false) String description,
                         @RequestParam(required = false) String estimatedHours,
                         @RequestParam(required = false) String detail,
                         @RequestParam(required = false) String paintRequired,
                         @RequestParam(required = false) String faultCode,
                         RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            Specialty specialty = enumValue(Specialty.class, type, "Job type");
            // One "detail" field in the form: the component, body area or electrical system of the job type
            String component = specialty == Specialty.ENGINE ? text(detail) : null;
            String bodyArea = specialty == Specialty.BODYWORK ? text(detail) : null;
            String system = specialty == Specialty.ELECTRICAL ? text(detail) : null;
            RepairJobRequest request = forms.validate(new RepairJobRequest(specialty, text(description),
                    decimal(estimatedHours, "Estimated hours"), component, bodyArea,
                    specialty == Specialty.BODYWORK ? checked(paintRequired) : null, system,
                    specialty == Specialty.ELECTRICAL ? text(faultCode) : null));
            RepairJob job = repairOrderService.addJob(code, request);
            redirect.addFlashAttribute("message", "Job #" + job.getId() + " (" + job.getRequiredSpecialty()
                    + ") added to " + code);
            return orderPage(code);
        });
    }

    @PostMapping("/repair-orders/{code}/jobs/{jobId}/mechanics")
    public String assignMechanic(@PathVariable String code, @PathVariable Long jobId,
                                 @RequestParam(required = false) String mechanicCode, RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            String mechanic = text(mechanicCode);
            if (mechanic == null) {
                throw new InvalidRequestException("Choose a mechanic");
            }
            RepairJob job = repairOrderService.assignMechanic(code, jobId, mechanic);
            redirect.addFlashAttribute("message", "Mechanic " + mechanic + " assigned to job #" + job.getId());
            return orderPage(code);
        });
    }

    @PostMapping("/repair-orders/{code}/jobs/{jobId}/hours")
    public String logHours(@PathVariable String code, @PathVariable Long jobId,
                           @RequestParam(required = false) String hours,
                           @RequestParam(required = false) String workDate,
                           @RequestParam(required = false) String notes,
                           RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            WorkLogRequest request = forms.validate(new WorkLogRequest(decimal(hours, "Hours"),
                    date(workDate, "Work date"), text(notes)));
            WorkLog workLog = repairOrderService.logHours(code, jobId, request);
            redirect.addFlashAttribute("message", workLog.getHours() + " h logged on job #" + jobId);
            return orderPage(code);
        });
    }

    @PostMapping("/repair-orders/{code}/jobs/{jobId}/complete")
    public String completeJob(@PathVariable String code, @PathVariable Long jobId, RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            repairOrderService.completeJob(code, jobId);
            redirect.addFlashAttribute("message", "Job #" + jobId + " marked as done");
            return orderPage(code);
        });
    }

    @PostMapping("/repair-orders/{code}/jobs/{jobId}/unlock")
    public String unlockJob(@PathVariable String code, @PathVariable Long jobId, RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            repairOrderService.unlockJob(code, jobId);
            redirect.addFlashAttribute("message", "Lock on job #" + jobId + " released");
            return orderPage(code);
        });
    }

    // ---------- Spare parts on an order (F5) ----------

    @PostMapping("/repair-orders/{code}/jobs/{jobId}/parts")
    public String addPart(@PathVariable String code, @PathVariable Long jobId,
                          @RequestParam(required = false) String partCode,
                          @RequestParam(required = false) String quantity,
                          RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            PartUsageRequest request = forms.validate(new PartUsageRequest(text(partCode),
                    integer(quantity, "Quantity")));
            PartUsageService.PartLineResult result = partUsageService.addPart(code, jobId, request);
            redirect.addFlashAttribute("message", result.usage().getQuantity() + " x "
                    + result.usage().getPart().getName() + " added to job #" + jobId
                    + " (" + result.usage().getStatus() + ")");
            if (result.costWarning() != null) {
                redirect.addFlashAttribute("warning", result.costWarning());
            }
            return orderPage(code);
        });
    }

    @PostMapping("/repair-orders/{code}/jobs/{jobId}/parts/{usageId}/consume")
    public String consumePart(@PathVariable String code, @PathVariable Long jobId, @PathVariable Long usageId,
                              RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            PartUsageService.PartLineResult result = partUsageService.consumePart(code, jobId, usageId);
            redirect.addFlashAttribute("message", result.usage().getPart().getName() + " used on job #" + jobId);
            if (result.costWarning() != null) {
                redirect.addFlashAttribute("warning", result.costWarning());
            }
            return orderPage(code);
        });
    }

    // ---------- Quotes, invoice and payments (F6) ----------

    @PostMapping("/repair-orders/{code}/quotes")
    public String createQuote(@PathVariable String code, @RequestParam(required = false) String notes,
                              RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            Quote quote = quoteService.createQuote(code, text(notes));
            redirect.addFlashAttribute("message", "Quote " + quote.getCode() + " created: "
                    + quote.getTotalAmount() + " EUR (draft)");
            return orderPage(code);
        });
    }

    /** send, approve or reject. */
    @PostMapping("/repair-orders/{code}/quotes/{quoteCode}/{action}")
    public String changeQuote(@PathVariable String code, @PathVariable String quoteCode, @PathVariable String action,
                              @RequestParam(required = false) String reason, RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            Quote quote = switch (action) {
                case "send" -> quoteService.send(quoteCode);
                case "approve" -> quoteService.approve(quoteCode);
                case "reject" -> quoteService.reject(quoteCode, text(reason));
                default -> throw new InvalidRequestException("Unknown quote action '" + action + "'");
            };
            redirect.addFlashAttribute("message", "Quote " + quote.getCode() + " is now " + quote.getStatus());
            return orderPage(code);
        });
    }

    @PostMapping("/repair-orders/{code}/invoice")
    public String createInvoice(@PathVariable String code, @RequestParam(required = false) String acceptOverQuote,
                                RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            Invoice invoice = invoiceService.createInvoice(code, checked(acceptOverQuote));
            redirect.addFlashAttribute("message", "Invoice " + invoice.getCode() + " issued: "
                    + invoice.getTotalAmount() + " EUR");
            return orderPage(code);
        });
    }

    @PostMapping("/repair-orders/{code}/payments")
    public String recordPayment(@PathVariable String code,
                                @RequestParam(required = false) String invoiceCode,
                                @RequestParam(required = false) String amount,
                                @RequestParam(required = false) String method,
                                @RequestParam(required = false) String reference,
                                RedirectAttributes redirect) {
        return attempt(redirect, orderPage(code), () -> {
            String invoice = text(invoiceCode) != null ? text(invoiceCode)
                    : invoiceService.getInvoiceForOrder(code).getCode();
            PaymentRequest request = forms.validate(new PaymentRequest(decimal(amount, "Amount"),
                    enumValue(PaymentMethod.class, method, "Payment method"), text(reference)));
            Payment payment = paymentService.recordPayment(invoice, request);
            redirect.addFlashAttribute("message", "Payment " + payment.getCode() + " of "
                    + payment.getAmount() + " EUR recorded");
            return orderPage(code);
        });
    }

    // ---------- Spare parts stock (F5) ----------

    @PostMapping("/parts")
    public String createPart(@RequestParam(required = false) String partNumber,
                             @RequestParam(required = false) String name,
                             @RequestParam(required = false) String unitPrice,
                             @RequestParam(required = false) String initialStock,
                             @RequestParam(required = false) String reorderLevel,
                             RedirectAttributes redirect) {
        return attempt(redirect, "/parts", () -> {
            SparePartRequest request = forms.validate(new SparePartRequest(text(partNumber), text(name),
                    decimal(unitPrice, "Unit price"), integer(initialStock, "Initial stock"),
                    integer(reorderLevel, "Reorder level")));
            SparePart part = sparePartService.createPart(request);
            redirect.addFlashAttribute("message", "Part " + part.getCode() + " " + part.getName() + " added");
            return "/parts";
        });
    }

    @PostMapping("/parts/{code}/stock")
    public String addStock(@PathVariable String code, @RequestParam(required = false) String quantity,
                           @RequestParam(required = false) String back, RedirectAttributes redirect) {
        String page = safeReturnPath(back, "/parts");
        return attempt(redirect, page, () -> {
            Integer amount = integer(quantity, "Quantity");
            if (amount == null) {
                throw new InvalidRequestException("Quantity is required");
            }
            SparePart part = sparePartService.addStock(code, amount);
            redirect.addFlashAttribute("message", amount + " added to " + part.getName() + ": "
                    + part.getStockQuantity() + " in stock");
            return page;
        });
    }

    // ---------- Mechanic pay rule (F7) ----------

    @PostMapping("/mechanic-pay/rule")
    public String changePayRule(@RequestParam(required = false) String type, @RequestParam(required = false) String value,
                                RedirectAttributes redirect) {
        return attempt(redirect, "/mechanic-pay", () -> {
            PaymentRuleType ruleType = enumValue(PaymentRuleType.class, type, "Rule type");
            if (ruleType == null) {
                throw new InvalidRequestException("Rule type is required");
            }
            var setting = mechanicPayService.changeRule(ruleType, decimal(value, "Value"));
            redirect.addFlashAttribute("message", "Mechanic pay rule is now: " + setting.describe());
            return "/mechanic-pay";
        });
    }

    // ---------- Helpers ----------

    /**
     * Runs the form's action. Success: redirect to the page it returns. A business rule or a wrong value:
     * redirect to {@code pageOnError} with the reason, nothing is saved (the service transaction rolled back).
     */
    private String attempt(RedirectAttributes redirect, String pageOnError, Supplier<String> action) {
        try {
            return "redirect:" + action.get();
        } catch (WorkshopException | IllegalArgumentException | IllegalStateException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:" + pageOnError;
        } catch (OptimisticLockingFailureException e) {
            log.info("Concurrent change on a web form: {}", e.getMessage());
            redirect.addFlashAttribute("error",
                    "Someone else changed this record at the same moment. Reload the page and try again.");
            return "redirect:" + pageOnError;
        }
    }

    private String user() {
        return userContext.currentUsername();
    }

    private static String orderPage(String code) {
        return "/repair-orders/" + code;
    }
}
