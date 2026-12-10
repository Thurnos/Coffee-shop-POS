package com.brewpos.api;

import com.brewpos.api.Dtos.CreateOrderRequest;
import com.brewpos.api.Dtos.OrderView;
import com.brewpos.domain.CustomerOrder;
import com.brewpos.printing.PrintService;
import com.brewpos.service.EventBroadcaster;
import com.brewpos.service.OrderService;
import com.brewpos.service.TicketService;
import com.brewpos.service.TicketService.Ticket;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Class-level @Transactional keeps one transaction per request, so lazy relations can be mapped safely. */
@RestController
@RequestMapping("/api")
@Transactional
public class OrderController {
    private final OrderService service;
    private final TicketService tickets;
    private final EventBroadcaster events;
    private final PrintService printing;

    public OrderController(OrderService service, TicketService tickets, EventBroadcaster events,
                           PrintService printing) {
        this.service = service;
        this.tickets = tickets;
        this.events = events;
        this.printing = printing;
    }

    /** Take payment and create the order. The response carries everything needed to print. */
    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderView create(@Valid @RequestBody CreateOrderRequest req) {
        return Views.of(service.create(req));
    }

    /** Barista/kitchen queue: new, preparing and ready orders, oldest first. */
    @GetMapping("/orders/queue")
    public List<OrderView> queue() {
        return service.openQueue().stream().map(Views::of).toList();
    }

    @GetMapping("/orders/{id}")
    public OrderView get(@PathVariable Long id) {
        return Views.of(service.get(id));
    }

    @PostMapping("/orders/{id}/advance")
    public OrderView advance(@PathVariable Long id) {
        return Views.of(service.advance(id));
    }

    @PostMapping("/orders/{id}/void")
    public OrderView voidOrder(@PathVariable Long id) {
        return Views.of(service.voidOrder(id));
    }

    /** Reprint: what = receipt, tickets or all. The job goes through the same persistent print queue. */
    @PostMapping("/orders/{id}/print")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void reprint(@PathVariable Long id, @RequestParam(defaultValue = "all") String what) {
        CustomerOrder o = service.get(id);
        printing.enqueueOrder(o, !what.equals("tickets"), !what.equals("receipt"));
    }

    @GetMapping(value = "/orders/{id}/receipt", produces = MediaType.TEXT_PLAIN_VALUE)
    public String receipt(@PathVariable Long id) {
        return tickets.receipt(service.get(id));
    }

    /** Separate slip per station (BARISTA / KITCHEN), independent of the customer receipt. */
    @GetMapping("/orders/{id}/tickets")
    public List<Ticket> tickets(@PathVariable Long id) {
        CustomerOrder o = service.get(id);
        return tickets.stationTickets(o);
    }

    /** Live stream: every screen subscribes here and receives an "order" event on any change. */
    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return events.subscribe();
    }
}
