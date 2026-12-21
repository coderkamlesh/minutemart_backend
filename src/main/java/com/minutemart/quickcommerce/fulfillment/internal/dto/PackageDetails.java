package com.minutemart.quickcommerce.fulfillment.internal.dto;

import java.util.List;

public record PackageDetails(PackageReceipt receipt, List<PackageLine> contents) {
    public PackageDetails {
        contents = List.copyOf(contents);
    }
}
