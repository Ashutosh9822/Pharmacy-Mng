package com.becoder.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class OAuth2CodeExchangeRequest {

    @NotBlank(message = "Authorization code is required.")
    @Size(max = 100, message = "Invalid authorization code.")
    private String code;

    public OAuth2CodeExchangeRequest() {
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }
}
