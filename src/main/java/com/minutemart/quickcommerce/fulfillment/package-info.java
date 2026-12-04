@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {
                "order :: events",
                "inventory :: api",
                "store :: api"
        }
)
package com.minutemart.quickcommerce.fulfillment;
