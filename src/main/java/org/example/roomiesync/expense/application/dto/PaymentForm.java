package org.example.roomiesync.expense.application.dto;

/** A proposed payment and its individual duplicate-submission token. */
public record PaymentForm(long from, long to, long cents, String requestKey) {}
