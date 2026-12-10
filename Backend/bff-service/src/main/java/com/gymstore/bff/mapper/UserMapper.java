package com.gymstore.bff.mapper;

import com.gymstore.bff.dto.internal.UserAccountData;
import com.gymstore.bff.dto.response.UserAccountDto;
import com.gymstore.bff.dto.response.UserAccountRow;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", uses = UserMapperSupport.class)
public interface UserMapper {

    @Mapping(target = "address", ignore = true)
    @Mapping(target = "avatarUrl", ignore = true)
    @Mapping(target = "id", source = "userId")
    @Mapping(target = "status", defaultValue = "ACTIVE")
    @Mapping(target = "createdAt", expression = "java(com.gymstore.bff.mapper.UserMapperSupport.formatNow())")
    UserAccountDto toDto(UserAccountData user);

    @Mapping(target = "role", source = "role", qualifiedByName = "toUserRole")
    @Mapping(target = "createdAt", source = "createdAt", qualifiedByName = "formatCreatedAt")
    UserAccountDto fromRow(UserAccountRow row);
}
