package com.onestroke.onestroke.model;

import lombok.Getter;

@Getter
public class ModelApiException extends RuntimeException {
    private final int httpStatus;
    private final String errorCode;

    public ModelApiException(int httpStatus, String errorCode, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
    }
}
