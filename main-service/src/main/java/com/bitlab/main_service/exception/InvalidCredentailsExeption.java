package com.bitlab.main_service.exception;

public class InvalidCredentailsExeption extends  RuntimeException {
    public InvalidCredentailsExeption(String message){
        super(message);
    }
}
