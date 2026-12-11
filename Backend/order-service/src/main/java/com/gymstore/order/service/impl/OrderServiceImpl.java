package com.gymstore.order.service.impl;

import com.gymstore.common.dto.response.PageResponse;
import com.gymstore.common.exception.ConflictException;
import com.gymstore.common.exception.ForbiddenException;
import com.gymstore.common.exception.ResourceNotFoundException;
import com.gymstore.common.security.JwtUser;
import com.gymstore.common.dto.order.request.CheckoutItem;
import com.gymstore.common.dto.order.request.CreateOrderRequest;
import com.gymstore.common.dto.order.request.UpdateStatusRequest;
import com.gymstore.common.dto.order.response.OrderDto;
import com.gymstore.order.entity.Order;
import com.gymstore.order.entity.OrderItem;
import com.gymstore.order.enums.OrderStatus;
import com.gymstore.order.kafka.OrderEventProducer;
import com.gymstore.order.mapper.OrderEventMapper;
import com.gymstore.order.mapper.OrderMapper;
import com.gymstore.order.repository.OrderRepository;
import com.gymstore.order.service.IOrderService;
import com.gymstore.order.service.MembershipService;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import com.gymstore.common.idempotency.IdempotencyExecutor;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OrderServiceImpl implements IOrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);

    OrderRepository orderRepository;
    OrderEventProducer eventProducer;
    OrderMapper mapper;
    OrderEventMapper eventMapper;
    IdempotencyExecutor idempotency;
    MembershipService membershipService;

    @Override
    public PageResponse<OrderDto> listForCurrentUser(Pageable pageable) {
        String userId = JwtUser.userId();
        Page<Order> page = orderRepository.findByUserId(userId, pageable);
        return PageResponse.from(page.map(mapper::toDto));
    }

    @Override
    public PageResponse<OrderDto> listAll(Pageable pageable) {
        return PageResponse.from(orderRepository.findAll(pageable).map(mapper::toDto));
    }

    @Override
    public OrderDto getOrderInternal(Long id) {
        Order order = orderRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Đơn hàng", id));
        return mapper.toDto(order);
    }

    @Override
    public OrderDto getOrder(Long id) {
        Order order = orderRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Đơn hàng", id));
        String userId = JwtUser.userId();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        log.info("getOrder({}) - userId={}, auth={}, authorities={}",
                id, userId,
                authentication != null ? authentication.getClass().getSimpleName() : "NULL",
                authentication != null ? authentication.getAuthorities() : "NULL");

        boolean canViewAnyOrder = JwtUser.isStaffOrAdmin();
        if (!canViewAnyOrder && (userId == null || !userId.equals(order.getUserId()))) {
            log.warn("getOrder({}) - DENIED: userId={} không có ROLE_STAFF/ROLE_ADMIN và không phải chủ đơn (ownerId={}). Authorities={}",
                    id, userId, order.getUserId(),
                    authentication != null ? authentication.getAuthorities() : "NULL");
            throw new ForbiddenException("Bạn không có quyền xem đơn này");
        }
        return mapper.toDto(order);
    }

    @Override
    @Transactional
    public OrderDto cancelOrder(Long id) {
        Order order = orderRepository.findLockedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Đơn hàng", id));
        String userId = JwtUser.userId();
        if (!JwtUser.isStaffOrAdmin() && (userId == null || !userId.equals(order.getUserId()))) {
            throw new ForbiddenException("Bạn không có quyền huỷ đơn hàng này");
        }
        if ("VNPAY".equals(order.getPaymentMethod())) {
            throw new ConflictException("Đơn VNPAY cần đối soát kết quả thanh toán trước khi hủy. Vui lòng liên hệ hỗ trợ.");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return mapper.toDto(order);
        }
        if (order.getStatus() != OrderStatus.PENDING && order.getStatus() != OrderStatus.RESERVED && order.getStatus() != OrderStatus.PAYMENT_FAILED) {
            throw new ConflictException("Chỉ huỷ được đơn PENDING, RESERVED hoặc PAYMENT_FAILED");
        }
        return updateStatus(id, new UpdateStatusRequest("CANCELLED", "Khách hàng yêu cầu huỷ"));
    }

    @Override
    @Transactional
    public OrderDto createOrder(CreateOrderRequest req) {
        return idempotency.execute("create-order", req.processInstanceId(), req, OrderDto.class, () -> createNewOrder(req));
    }

    private OrderDto createNewOrder(CreateOrderRequest req) {
        String orderNumber = "GS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Order order = mapper.toEntity(req, orderNumber);

        java.math.BigDecimal itemsSubtotal = java.math.BigDecimal.ZERO;
        for (CheckoutItem ci : req.items()) {
            OrderItem item = mapper.toItemEntity(ci);
            order.addItem(item);
            if (item.getSubtotal() != null) {
                itemsSubtotal = itemsSubtotal.add(item.getSubtotal());
            }
        }
        java.math.BigDecimal discount = itemsSubtotal.subtract(order.getTotalAmount()).max(java.math.BigDecimal.ZERO);
        order.setDiscountAmount(discount);

        order.addHistory(mapper.createHistory(OrderStatus.PENDING, "Đơn hàng vừa tạo"));

        order = orderRepository.save(order);
        log.info("Tạo đơn {} cho user {}", order.getOrderNumber(), order.getUserId());
        return mapper.toDto(order);
    }

    @Override
    @Transactional
    public OrderDto updateStatus(Long id, UpdateStatusRequest req) {
        Order order = orderRepository.findLockedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Đơn hàng", id));
        OrderStatus newStatus = OrderStatus.valueOf(req.status());
        var actor = SecurityContextHolder.getContext().getAuthentication();
        boolean staffOnly = actor != null
                && actor.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"))
                && actor.getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (staffOnly && !(newStatus == OrderStatus.COMPLETED
                && (order.getStatus() == OrderStatus.AWAITING_DELIVERY
                || (order.getStatus() == OrderStatus.PAID && !"VNPAY".equals(order.getPaymentMethod()))))) {
            throw new ForbiddenException("Nhân viên chỉ được hoàn tất giao hàng cho đơn đã đủ điều kiện xử lý");
        }
        if (order.getStatus() == newStatus) {
            return mapper.toDto(order);
        }
        if (order.getStatus() == OrderStatus.COMPLETED || order.getStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException("Không thể thay đổi trạng thái của đơn đã kết thúc");
        }
        if (newStatus == OrderStatus.CANCELLED
                && order.getStatus() != OrderStatus.PENDING
                && order.getStatus() != OrderStatus.RESERVED
                && order.getStatus() != OrderStatus.PAYMENT_FAILED) {
            throw new ConflictException("Đơn đã được chấp nhận giao hàng; cần quy trình trả hàng/hoàn tiền riêng");
        }
        if ((newStatus == OrderStatus.PENDING && order.getStatus() != OrderStatus.PAYMENT_FAILED)
                || (newStatus == OrderStatus.RESERVED && order.getStatus() != OrderStatus.PENDING)) {
            throw new ConflictException("Không thể đưa đơn hàng về trạng thái trước đó");
        }
        order.setStatus(newStatus);

        if (newStatus == OrderStatus.COMPLETED) {
            order.setCompletedAt(LocalDateTime.now());
        } else if (newStatus == OrderStatus.CANCELLED) {
            order.setCancelledAt(LocalDateTime.now());
            if (req.note() != null) {
                order.setCancelReason(req.note());
            }
        }

        order.addHistory(mapper.createHistory(newStatus, req.note()));

        if (newStatus == OrderStatus.AWAITING_DELIVERY || newStatus == OrderStatus.COMPLETED) {
            membershipService.awardPointsForOrder(order);
        }

        order = orderRepository.save(order);

        if (newStatus == OrderStatus.AWAITING_DELIVERY || newStatus == OrderStatus.COMPLETED) {
            eventProducer.publishOrderCompleted(eventMapper.toCompletedEvent(order));
        } else if (newStatus == OrderStatus.CANCELLED) {
            eventProducer.publishOrderCancelled(eventMapper.toCancelledEvent(order));
        }
        return mapper.toDto(order);
    }

    @Override
    @Transactional
    public void setProcessInstanceId(Long orderId, String processInstanceId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Đơn hàng", orderId));
        order.setProcessInstanceId(processInstanceId);
        orderRepository.save(order);
    }
}
