package com.gymstore.payment.dto;

import lombok.Getter;
import lombok.Setter;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Component
@ConfigurationProperties(prefix = "bank")
@Setter 
public class BankConfig {

    private String name;
    private String accountNumber;
    private String accountHolder;
    private String transferNotePrefix = "GAINOVA";

}
