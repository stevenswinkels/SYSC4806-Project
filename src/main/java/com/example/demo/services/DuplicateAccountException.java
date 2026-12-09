package com.example.demo.services;

public class DuplicateAccountException extends RuntimeException {
    public DuplicateAccountException(String message) { super(message); }
}