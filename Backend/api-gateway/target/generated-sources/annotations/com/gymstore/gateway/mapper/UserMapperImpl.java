package com.gymstore.gateway.mapper;

import com.gymstore.gateway.dto.internal.UserAccountData;
import com.gymstore.gateway.dto.response.UserAccountDto;
import com.gymstore.gateway.dto.response.UserAccountRow;
import com.gymstore.gateway.enums.UserRole;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-11-30T12:55:07+0700",
    comments = "version: 1.5.5.Final, compiler: javac, environment: Java 21.0.8 (Oracle Corporation)"
)
@Component
public class UserMapperImpl implements UserMapper {

    @Override
    public UserAccountDto toDto(UserAccountData user) {
        if ( user == null ) {
            return null;
        }

        String id = null;
        String status = null;
        String username = null;
        String email = null;
        String fullName = null;
        String phone = null;
        UserRole role = null;

        id = user.userId();
        if ( user.status() != null ) {
            status = user.status();
        }
        else {
            status = "ACTIVE";
        }
        username = user.username();
        email = user.email();
        fullName = user.fullName();
        phone = user.phone();
        role = user.role();

        String address = null;
        String avatarUrl = null;
        String createdAt = com.gymstore.gateway.mapper.UserMapperSupport.formatNow();

        UserAccountDto userAccountDto = new UserAccountDto( id, username, email, fullName, phone, role, status, createdAt, address, avatarUrl );

        return userAccountDto;
    }

    @Override
    public UserAccountDto fromRow(UserAccountRow row) {
        if ( row == null ) {
            return null;
        }

        UserRole role = null;
        String createdAt = null;
        String id = null;
        String username = null;
        String email = null;
        String fullName = null;
        String phone = null;
        String status = null;
        String address = null;
        String avatarUrl = null;

        role = UserMapperSupport.toUserRole( row.role() );
        createdAt = UserMapperSupport.formatCreatedAt( row.createdAt() );
        id = row.id();
        username = row.username();
        email = row.email();
        fullName = row.fullName();
        phone = row.phone();
        status = row.status();
        address = row.address();
        avatarUrl = row.avatarUrl();

        UserAccountDto userAccountDto = new UserAccountDto( id, username, email, fullName, phone, role, status, createdAt, address, avatarUrl );

        return userAccountDto;
    }
}
