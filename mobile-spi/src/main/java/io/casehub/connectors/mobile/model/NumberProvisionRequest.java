package io.casehub.connectors.mobile.model;

public record NumberProvisionRequest(String countryCode, NumberType type, String areaCode) {}
