@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {
                "cart :: api",
                "customer :: api",
                "inventory :: api",
                "payment :: api",
                "payment :: events"
        }
)
package com.minutemart.quickcommerce.order;
