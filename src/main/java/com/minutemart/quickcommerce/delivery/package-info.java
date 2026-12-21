@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {"fulfillment :: events", "fulfillment :: api", "identity :: api",
                "store :: api", "order :: api"}
)
package com.minutemart.quickcommerce.delivery;
