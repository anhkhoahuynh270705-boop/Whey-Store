package com.gymstore.workflow.mapper;

import com.gymstore.common.dto.order.request.CreateOrderRequest;
import com.gymstore.workflow.dto.ProcessVariables;
import com.gymstore.workflow.dto.StartProcessRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ProcessVariableMapper {

    ProcessVariables toProcessVariables(StartProcessRequest request);

    @Mapping(target = "userEmail", source = "variables.email")
    @Mapping(target = "userFullName", source = "variables.fullName")
    @Mapping(target = "processInstanceId", source = "processInstanceId")
    @Mapping(target = "shippingAddressDetail", source = "shippingAddressDetail")
    CreateOrderRequest toCreateOrderRequest(ProcessVariables variables, String processInstanceId,
            com.gymstore.common.dto.order.request.ShippingAddressRequest shippingAddressDetail);
}
