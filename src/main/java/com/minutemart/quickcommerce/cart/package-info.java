@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {
                "catalog::api",
                "customer::api",
                "inventory::api",
                "pricing::api",
                "promotion::api",
                "serviceability::api",
                "store::api"
        }
)
package com.minutemart.quickcommerce.cart;
