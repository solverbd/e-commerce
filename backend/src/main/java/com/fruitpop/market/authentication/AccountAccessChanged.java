package com.fruitpop.market.authentication;

/** Published inside the transaction that changes staff access. */
public record AccountAccessChanged(StaffRole role, String subject) {}
