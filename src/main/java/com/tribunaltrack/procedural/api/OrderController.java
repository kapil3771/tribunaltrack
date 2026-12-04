package com.tribunaltrack.procedural.api;

import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.procedural.api.dto.OrderDtos.AttachCertifiedCopyRequest;
import com.tribunaltrack.procedural.api.dto.OrderDtos.DraftOrderRequest;
import com.tribunaltrack.procedural.api.dto.OrderDtos.OrderResponse;
import com.tribunaltrack.procedural.api.dto.OrderDtos.PronounceOrderRequest;
import com.tribunaltrack.procedural.app.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Reasoned-order registry endpoints (PROC-004). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Procedural — Orders", description = "Draft, pronounce and certify reasoned orders")
public class OrderController {

    private final OrderService orders;

    public OrderController(OrderService orders) {
        this.orders = orders;
    }

    @PostMapping("/cases/{caseId}/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ORDER_MANAGE')")
    @Operation(summary = "Draft a reasoned order", description = "Reasoned text is mandatory.")
    public OrderResponse draft(
            @PathVariable Long caseId,
            @Valid @RequestBody DraftOrderRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return OrderResponse.from(orders.draft(
                caseId, request.hearingId(), request.orderType(), request.orderNumber(),
                request.title(), request.orderDate(), request.reasonedText(), actor(principal)));
    }

    @GetMapping("/cases/{caseId}/orders")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    @Operation(summary = "List reasoned orders for a case")
    public List<OrderResponse> listByCase(@PathVariable Long caseId) {
        return orders.listByCase(caseId).stream().map(OrderResponse::from).toList();
    }

    @GetMapping("/orders/{orderId}")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    @Operation(summary = "Get a reasoned order")
    public OrderResponse get(@PathVariable Long orderId) {
        return OrderResponse.from(orders.get(orderId));
    }

    @PatchMapping("/orders/{orderId}/pronounce")
    @PreAuthorize("hasAuthority('ORDER_MANAGE')")
    @Operation(summary = "Pronounce a draft order")
    public OrderResponse pronounce(
            @PathVariable Long orderId,
            @Valid @RequestBody PronounceOrderRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return OrderResponse.from(orders.pronounce(
                orderId, request.pronouncedDate(), request.pronouncedBy(), actor(principal)));
    }

    @PatchMapping("/orders/{orderId}/certified-copy")
    @PreAuthorize("hasAuthority('ORDER_MANAGE')")
    @Operation(summary = "Attach a certified-copy document", description = "Document must belong to the same case.")
    public OrderResponse attachCertifiedCopy(
            @PathVariable Long orderId,
            @Valid @RequestBody AttachCertifiedCopyRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return OrderResponse.from(orders.attachCertifiedCopy(
                orderId, request.documentId(), actor(principal)));
    }

    private static Long actor(AuthenticatedPrincipal principal) {
        return principal == null ? null : principal.userId();
    }
}
