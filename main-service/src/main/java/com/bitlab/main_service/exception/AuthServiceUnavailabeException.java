package com.bitlab.main_service.exception;

public class AuthServiceUnavailabeException  extends  RuntimeException{
    public AuthServiceUnavailabeException(String message, Throwable couse){
        super(message, couse);
    }
}
