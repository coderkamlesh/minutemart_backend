@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {
                "order :: events",
                "order :: api",
                "inventory :: api",
                "store :: api"
        }
)
package com.minutemart.quickcommerce.fulfillment;
