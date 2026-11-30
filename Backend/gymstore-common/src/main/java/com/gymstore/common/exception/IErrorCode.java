package com.gymstore.common.exception;

public interface IErrorCode {

    String getCode();

    String getMessage();

    int getHttpStatus();
}
