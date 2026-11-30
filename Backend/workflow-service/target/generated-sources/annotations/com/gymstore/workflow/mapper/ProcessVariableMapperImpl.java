package com.gymstore.workflow.mapper;

import com.gymstore.common.dto.order.request.CheckoutItem;
import com.gymstore.common.dto.order.request.CreateOrderRequest;
import com.gymstore.common.dto.order.request.ShippingAddressRequest;
import com.gymstore.workflow.dto.ProcessVariables;
import com.gymstore.workflow.dto.StartProcessRequest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-11-28T20:56:20+0700",
    comments = "version: 1.5.5.Final, compiler: Eclipse JDT (IDE) 3.46.200.v20261008-1115, environment: Java 25.0.4.1 (Eclipse Adoptium)"
)
@Component
public class ProcessVariableMapperImpl implements ProcessVariableMapper {

    @Override
    public ProcessVariables toProcessVariables(StartProcessRequest request) {
        if ( request == null ) {
            return null;
        }

        String userId = null;
        String cartId = null;
        String paymentMethod = null;
        String shippingAddress = null;
        String email = null;
        String fullName = null;
        List<CheckoutItem> items = null;

        userId = request.userId();
        cartId = request.cartId();
        paymentMethod = request.paymentMethod();
        shippingAddress = request.shippingAddress();
        email = request.email();
        fullName = request.fullName();
        List<CheckoutItem> list = request.items();
        if ( list != null ) {
            items = new ArrayList<CheckoutItem>( list );
        }

        BigDecimal totalAmount = null;

        ProcessVariables processVariables = new ProcessVariables( userId, cartId, paymentMethod, shippingAddress, email, fullName, items, totalAmount );

        return processVariables;
    }

    @Override
    public CreateOrderRequest toCreateOrderRequest(ProcessVariables variables, String processInstanceId, ShippingAddressRequest shippingAddressDetail) {
        if ( variables == null && processInstanceId == null && shippingAddressDetail == null ) {
            return null;
        }

        String userEmail = null;
        String userFullName = null;
        String userId = null;
        String shippingAddress = null;
        String paymentMethod = null;
        List<CheckoutItem> items = null;
        BigDecimal totalAmount = null;
        if ( variables != null ) {
            userEmail = variables.email();
            userFullName = variables.fullName();
            userId = variables.userId();
            shippingAddress = variables.shippingAddress();
            paymentMethod = variables.paymentMethod();
            List<CheckoutItem> list = variables.items();
            if ( list != null ) {
                items = new ArrayList<CheckoutItem>( list );
            }
            totalAmount = variables.totalAmount();
        }
        String processInstanceId1 = null;
        processInstanceId1 = processInstanceId;
        ShippingAddressRequest shippingAddressDetail1 = null;
        shippingAddressDetail1 = shippingAddressDetail;

        CreateOrderRequest createOrderRequest = new CreateOrderRequest( userId, userEmail, userFullName, shippingAddress, paymentMethod, items, totalAmount, processInstanceId1, shippingAddressDetail1 );

        return createOrderRequest;
    }
}
