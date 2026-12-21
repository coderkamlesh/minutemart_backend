@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {
                "catalog::events", "store::events", "warehouse::events", "store::api", "warehouse::api"
        }
)
package com.minutemart.quickcommerce.inventory;
