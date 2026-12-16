@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {
                "order :: events",
                "order :: api",
                "fulfillment :: events",
                "payment :: events"
        }
)
package com.minutemart.quickcommerce.notification;
