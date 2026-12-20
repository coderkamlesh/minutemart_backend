# MinuteMart client implementation plan

**Status:** Proposed roadmap. The client platforms and development sequence are decided. API availability, business policies, and additional dependencies still need verification.

## 1. Product scope

Build the Operations web application and the native Consumer Android application together from day one. Start with the work required to put products on sale. Complete each business capability across both clients before moving to the next one.

| Client | Audience | Platform | Start |
| --- | --- | --- | --- |
| Operations | Administrators, store managers, inventory staff, pickers, packers, support, finance, marketing, dispatchers | Responsive web, desktop-first with mobile task screens | Phase 1 |
| Consumer | Shoppers | Native Android, Kotlin | Phase 1 |
| Rider | Delivery partners | Dedicated mobile app; platform decision deferred | Phase 15 |

The initial release has two client applications. The delivery phase brings the total to three. A consumer website, PWA, iOS client, and separate staff applications are outside the initial scope. Revisit consumer web only if browser access or public product discovery becomes a business requirement.

**First milestone:** A store operator can create a product, assign a price, and receive stock. A shopper using an Android device can select a serviceable address, find that product, select a variant, and see current price and availability.

## 2. Delivery model

```text
Operations web               Consumer Android          Rider (later)
       |                             |                        |
       +-----------------------------+------------------------+
                                     |
                            Backend HTTP APIs
                                     |
                     MinuteMart modular monolith
                                     |
                          Module-owned storage
```

Clients communicate through the backend. Each client has its own navigation, UI, state, release process, and application-specific models. The backend owns permissions, store allocation, sale eligibility, prices, stock reservations, totals, payment confirmation, and order transitions.

### How to deliver a feature

1. Review the existing backend handoff documents and verify the actual endpoint, authorization, models, and failure cases. Record missing capabilities separately.
2. Define one observable outcome for each affected user. Agree on identifiers, units, currency, timestamps, sorting, pagination, and freshness expectations.
3. Sketch both screens and their loading, empty, error, and recovery states. Prepare example responses containing synthetic data.
4. Build the operator workflow and Android shopping experience in the same iteration. If an endpoint is missing, use an explicitly labelled development fixture and keep the integration task open.
5. Verify each client against the real backend in a test environment. Repeat the workflow with a different store and with a user lacking permission.
6. Record evidence, outstanding contract gaps, and release constraints. A fixture-only demonstration does not pass an integration milestone.

Example: create a category on the web, publish it according to the backend contract, refresh Android, verify its position, deactivate it, and confirm the expected behavior on both the list and an already-open detail screen.

## 3. Client architecture

### 3.1 Code organization

Keep this plan in the backend repository under `docs/frontend/`. The following client layout is illustrative. Repository placement and build tooling are decisions for Phase 0. Start with one deployable web application and one installable Android application. Avoid creating speculative packages or empty feature directories.

```text
operations-web/
  src/
    app/                 # Bootstrap, providers, navigation, layouts
    modules/             # Business features
    shared/              # Business-neutral web components and utilities

consumer-android/
  app/
    .../
      app/               # Application startup and navigation
      feature/           # Shopping journeys
      core/              # Shared Android infrastructure and design system
```

Share API descriptions, design values, example payloads, terminology, and acceptance scenarios across platforms. Keep TypeScript and Kotlin implementations independent. A web workspace with shared packages can be evaluated if a second web application appears.

### 3.2 Operations web

**Selected stack:** React 19, TypeScript, Vite, Tailwind CSS, shadcn/ui, React Router, Axios, React Hook Form, TanStack Query, and Zustand.

| Concern | Planned owner |
| --- | --- |
| Application shell, route composition, top-level error handling | Application layer |
| Navigation, shareable filters, sorting, pagination | React Router and URL |
| HTTP transport and common failure handling | Axios infrastructure |
| Remote data, mutations, refresh and cache policies | TanStack Query |
| Form values and field errors | React Hook Form |
| Cross-screen client preferences | Zustand, only when needed |
| Temporary interaction state | Local React state |
| Visual primitives and styling | shadcn/ui and Tailwind CSS |

Proposed features: identity, access control, dashboard, store, catalog, pricing, inventory, procurement, promotion, customer, order, fulfillment, payment, delivery, reporting, settings.

Example for a mature catalog feature:

```text
modules/catalog/
  index.ts               # Intentional public exports
  api/                   # Catalog requests and response contracts
  queries/               # Read operations and cache keys
  mutations/             # Writes and affected reads
  pages/                 # Route destinations
  components/            # Product form, table, image editor, filters
  model/                 # Feature models and validation rules
```

Introduce folders as needed. Keep request logic out of rendering components. Do not copy server results into a second global store. Separate product administration models from consumer-facing representations.

### 3.3 Consumer Android

**Selected platform:** native Android in Kotlin, developed alongside Operations web from Phase 1. The proposed stack below guides implementation. Verify compatible versions, minimum Android support, and required build plugins before adding dependencies. Record device coverage, application ID, environment separation, and signing ownership before distribution.

#### 3.3.1 SDK, tooling, and dependencies

Use Android Studio and the SDK Manager for the target Android platform, build tools, and emulator images. Start with a Compose-based Empty Activity. Inspect the generated project before adding anything: the template may already declare several AndroidX dependencies. Installing the Android SDK alone does not include every Jetpack library.

Use Gradle Kotlin DSL for build files and `gradle/libs.versions.toml` for dependency aliases and versions. Declare the libraries each module uses in its Gradle build file. Use the Compose BOM for compatible Compose versions and explicitly select the required components. Review versions for other libraries independently.

| Introduce | Proposed tools or libraries | First use |
| --- | --- | --- |
| Phase 1 | Kotlin, Android Studio, Gradle Kotlin DSL, version catalog | Build, install, and run the first app on an emulator and a physical device |
| Phase 1 | Jetpack Compose, Activity Compose, Material 3, Compose UI tooling | Host the UI, define the app theme, and preview screens |
| Phases 1–2 | Navigation 3 | Connect Home, Categories, Orders, and Account; verify Back behavior |
| Phases 1–2 | Lifecycle ViewModel, ViewModel Compose, Lifecycle Runtime Compose | Own screen state and observe it while the UI is active |
| Phases 1–2 | Kotlin Coroutines and StateFlow | Run asynchronous work and expose observable screen state |
| Phase 3 | Retrofit, OkHttp, Kotlin Serialization and a compatible converter | Call backend endpoints, handle transport concerns, and decode JSON |
| Phase 3 | Hilt | Provide the HTTP client, feature APIs, repositories, and ViewModels through constructor injection |
| Phase 4 | DataStore | Remember non-sensitive preferences such as a selected location identifier; revalidate on restore |
| Phases 5–6 | Coil with network image support | Load category and product images with placeholders and failure states |

Build the first screens with Compose and Material 3. Keep the application online-first. Introduce each dependency when its first use is ready, and check the generated dependency list for duplicates.

#### 3.3.2 Feature-based MVVM and unidirectional data flow

Proposed features: identity, location, home, catalog, search, cart, address, profile, checkout, payment, order, tracking, promotions, support.

```text
feature/catalog/
  ui/
    CatalogScreen.kt
    ProductDetailsScreen.kt
    components/
      ProductCard.kt
      CategoryChip.kt
  presentation/
    CatalogViewModel.kt
    CatalogUiState.kt
    CatalogAction.kt
  data/
    CatalogApi.kt
    CatalogRepository.kt
    dto/
      ProductResponse.kt
  model/
    Product.kt
```

```text
User action → ViewModel → Repository → API → Backend
                              ↑                 |
                              └──── Response ───┘
Repository result → ViewModel → StateFlow<CatalogUiState> → Compose UI
```

For example, selecting a category sends an action to `CatalogViewModel`. The ViewModel updates the selected category and loading state, then requests products from `CatalogRepository`. The repository maps the response to shopper-facing models. The ViewModel publishes products, an empty result, or a recoverable error. If the location or category changes during loading, discard the obsolete result.

- Keep reusable UI components focused on rendering values and reporting actions. Keep temporary visual state local and move shared screen decisions into the ViewModel.
- Keep navigation and application wiring in `app/`. Use `core/` for reusable network infrastructure, design primitives, preference storage, and common error handling. Keep product visibility and cart behavior in their owning features.
- Start with direct repository calls from the ViewModel. Extract a use case only when a business operation needs coordination or reuse across screens.
- Start with feature packages in one application. Introduce separate build modules only where isolation, ownership, or build performance justifies the cost.
- Keep screen state explicit: selected variant, displayed price, availability, loading, stale content, error, and retry action.
- Route reads and writes through feature-owned data access. Centralize session handling, transport errors, and safe local persistence.
- Preserve navigation context, search, selection, and scroll position across recreation where appropriate. Restore identifiers and reload authoritative data after process death.
- Support Android Back behavior, keyboard handling, system insets, text scaling, screen readers, and different screen sizes.
- Provide manual address entry when location access is denied. Request permissions when the user starts the relevant action.
- Treat cached catalog information as potentially stale. Revalidate before accepting a purchase. Never silently replay an uncertain checkout or payment operation.
- Handle app backgrounding, interrupted connectivity, and return from external payment flows. Reconcile an existing attempt before offering another submission.
- Keep credentials out of logs, ordinary preferences, backups, and diagnostic attachments. Select storage based on the verified authentication contract.

#### 3.3.3 Optional libraries and decision points

| Candidate | Introduce when | Decision or safeguard |
| --- | --- | --- |
| Location services, Maps SDK, Places SDK | Phases 4 or 11, if automatic location, a map pin, or address suggestions are required | Keep manual address entry available. Review coverage, cost, permissions, and privacy before selecting a provider. |
| Paging 3 | Phase 9, if large search or catalog results require incremental loading | Match the backend pagination contract and reset results on store or filter changes. |
| Room | Structured local queries or durable history become necessary | Start with recently viewed items or drafts. Define retention, migrations, and account cleanup. Revalidate prices and stock online. |
| WorkManager | A deferred task must survive app restarts | Define retry limits and duplicate protection. Never schedule a blind checkout or payment retry. |
| Payment gateway SDK | Phase 13, after provider approval | Test external app return, cancellation, process death, and backend reconciliation. |
| Firebase Cloud Messaging | Order or delivery notifications are approved | Handle denied notification permission and fetch current status when opening a notification. |
| Firebase Crashlytics or another crash reporter | Before production distribution | Review collected data and redact credentials, addresses, and payment details. |
| Analytics SDK | An approved measurement requirement exists | Define events, consent, retention, and access before collection. |
| CameraX | An approved Android camera workflow appears | Keep staff-only scanning out of the Consumer app. |

#### 3.3.4 Android testing and learning sequence

Use this sequence to learn Android while delivering working features. The test tools are candidates; confirm versions and add them only when the corresponding checks are introduced.

| Stage | Learn and implement | First verification |
| --- | --- | --- |
| Phase 1 | Kotlin null safety, data classes, sealed types, extension functions, Activity lifecycle | Launch on a device and use JUnit to check model mapping and missing fields. |
| Phase 2 | Compose, recomposition, state hoisting, Material 3, navigation | Use Compose UI tests for selection, Back navigation, and visible error states. Check large text and recreation on a device. |
| Phases 2–3 | ViewModel, coroutines, StateFlow, lifecycle-aware observation | Use coroutine test utilities to verify loading, success, failure, and retry. Consider Turbine for complex emission sequences. |
| Phase 3 | HTTP requests, JSON mapping, Hilt, session handling | Use MockWebServer for response and timeout scenarios. Prefer simple fakes; consider MockK when interaction checks are necessary. |
| Phases 4–8 | Permissions, DataStore, image loading, store-aware refresh | Deny location access, restart the app, change stores during loading, and test broken image URLs. |
| Phases 9–15 | Pagination, process restoration, payment return, order tracking | Interrupt checkout, reopen the app, and reconcile the existing order against a test backend. |
| Before release | Performance profiling, signing, internal distribution, staged rollout | Verify an upgrade from the previous test build and inspect diagnostics for sensitive data. |

### 3.4 Boundaries and data ownership

- Organize by business capability or user journey. A consumer product page may combine catalog, pricing, and availability through approved backend contracts.
- Expose narrow feature entry points. Prohibit cross-feature imports of implementation details and circular dependencies. Use automated checks where feasible.
- Compose features at the application layer. Keep shared code business-neutral. Extract reusable components after concrete reuse appears.
- Scope cached results by relevant account, store, location, variant, and filter inputs. Clear protected data on logout or account change.
- Never let a late response for a previous store replace current-store data. Refresh stale results when users resume a screen or change location.
- Define refresh behavior for each capability. An Operations write cannot directly invalidate an Android device's cache. Begin with a documented refresh path and add live updates only if the business needs them.

## 4. Experience design

### Operations web

Keep the current store visible beside the user menu. Use permission-aware navigation, breadcrumbs, searchable tables, explicit units, server-side pagination, keyboard-accessible forms, unsaved-change warnings, and confirmation for consequential actions.

| Navigation group | Screens introduced over time |
| --- | --- |
| Dashboard | Store summary, low stock, open orders, alerts |
| Catalog | Categories, brands, products, variants, images |
| Inventory | Stock overview, inward, adjustments, movements, transfers |
| Pricing | Store prices, price history |
| Procurement | Suppliers, purchase orders, goods receipts |
| Orders | Queue, details, picking, packing, dispatch |
| Administration | Stores, users, roles, settings |
| Customer operations | Customer lookup, support, payments, refunds |
| Reporting | Sales, stock, fulfillment and reconciliation |

Use compact desktop layouts for administration and large, focused controls for staff carrying a phone during picking or packing. Show only implemented destinations relevant to the current user.

### Consumer Android

```text
Delivery location and serviceability
Search
Featured content, when configured
Category shortcuts
Product grid: image, name, pack size, price, availability
Persistent cart summary, when non-empty
Home | Categories | Orders | Account
```

Keep frequent actions within thumb reach. Make selected variants and price changes obvious. Preserve the shopper's place when navigating back from details. Distinguish a closed store, unsupported address, empty category, unavailable SKU, and network failure. Provide a clear recovery action for each.

### Design system

Agree on brand and semantic colors, typography, spacing, radius, iconography, currency and quantity formatting, contrast, and motion. Implement primitives separately for web and Android. Cover buttons, inputs, selection controls, cards, alerts, loading placeholders, confirmations, empty states, and retry actions as features need them. Do not rely on color alone to convey status.

## 5. Phased implementation

### Phase 0 — Contracts and decisions

- [ ] Inventory existing backend capabilities using `docs/api-handoff/`, relevant requests in `docs/bruno/`, and the owning backend modules. Mark each capability ready, partial, missing, or undecided.
- [ ] Agree on user roles, store scope, guest access, session expiry, login methods, account recovery, and error responses for each client.
- [ ] Define category visibility, product/variant/SKU relationships, image handling, units, monetary representation, stock semantics, and eligibility for sale.
- [ ] Clarify serviceability, address selection, cart ownership, reservation timing, order transitions, payment methods, and recovery from uncertain writes.
- [ ] Decide repository locations, tooling, Android device support, release ownership, environment access, API compatibility policy, and how architecture rules will be enforced.
- [ ] Prepare a test dataset with two stores, distinct prices and quantities, a disabled variant, an unserviceable address, and users with different access.
- [ ] Document decisions, outstanding owners, and frontend conventions. Obtain approval before introducing dependencies or changing public contracts.

**Exit:** The first vertical slice has verified contracts, clear acceptance criteria, and an explicit list of blockers. Later decisions can remain open until their owning phase.

### Phase 1 — Both application foundations

**Operations**

- [ ] Bootstrap the selected web stack, strict typing, import rules, formatting, routing, root providers, and test setup.
- [ ] Add development and production build profiles, shell-level errors, not-found and forbidden screens.

**Consumer Android**

- [ ] Bootstrap the Kotlin application, agreed build settings, package structure, navigation root, theme, and test targets.
- [ ] Establish a repeatable emulator and physical-device workflow, including access to the development backend.
- [ ] Configure separate development and release identities where needed. Keep signing secrets outside source control.

**Both**

- [ ] Establish independent build and test checks. Add environment identification, safe diagnostics, connectivity handling, and a smoke test.

**Exit:** The web application opens in a browser and the Android application installs and launches on a test device. Both can reach the intended test environment and report connection failures.

### Phase 2 — Design system and application shells

**Operations:** Build the sidebar, store selector placeholder, user menu, page heading, breadcrumbs, table and form layouts, responsive staff navigation, and empty dashboard.

**Consumer Android:** Build the location header, search entry, bottom navigation, home screen, category shortcuts, product grid, product detail preview, variant selector, and cart summary preview. Handle Back navigation and state restoration.

**Both:** Review representative fixtures for long names, missing images, large prices, no results, slow loading, and retryable errors. Check contrast, keyboard access, touch targets, and large text.

**Exit:** Both experiences can be reviewed without live catalog data. Android navigation survives recreation, and Operations remains usable at narrow widths.

### Phase 3 — Authentication and API integration

**Operations:** Implement staff login, current user lookup, logout, session restoration, permission-based navigation, protected actions, store scope, and explicit access-denied screens.

**Consumer Android:** Implement the approved guest flow, account entry, supported verification method, session restoration, logout, and return to the interrupted shopping task after sign-in. Add OTP resend and expiry only if supported.

**Both:** Normalize validation and service errors, handle expired sessions, cancel obsolete requests, restrict retries to safe operations, and remove protected cached data on account changes. Verify authorization with the backend.

**Exit:** Successful login, denied access, session expiry, logout, and account switching work without leaking previous user data. Guest access follows the verified contract.

### Phase 4 — Stores and serviceability

**Operations:** List, create, edit, activate, and deactivate stores. Add address, hours, assigned users, and delivery coverage controls where supported. Keep selected store visible during writes.

**Consumer Android:** Support manual address selection first, then optional current location. Display the resolved delivery area, closed-store state, unsupported address, and location-change confirmation. Handle denied permissions and stale location results.

**Exit:** A shopper can select an eligible address and receive the correct backend-selected context. Switching between two addresses never displays the previous store's results as current.

### Phase 5 — Categories and brands

**Operations:** Implement category and brand lists, create/edit forms, validation, images, activation, display order, search, and pagination. Introduce nested categories only if the catalog supports them.

**Consumer Android:** Display category shortcuts, all categories, category detail, brand labels, optional subcategory navigation, image fallback, and empty lists.

**Exit:** A category created in Operations appears on Android after the agreed refresh. Deactivation and direct navigation to a stale category follow the visibility contract.

### Phase 6 — Product catalog and variants

**Operations**

- [ ] Product list, search, filters, details, create/edit forms, category and brand assignment, description, attributes, and status.
- [ ] Image upload, ordering, preview, retry, and error recovery.
- [ ] SKU, pack size, unit, variant status, optional barcode, variant images, and publication workflow.

**Consumer Android**

- [ ] Category listing, product cards, product details, gallery, pack size, attributes, and variant selection.
- [ ] Restore the selected variant after recreation. Handle stale product links, missing images, inactive variants, and no sellable variants.

**Exit:** A single product with multiple pack sizes can be managed on the web and inspected on Android. Purchase controls remain unavailable until the necessary sale conditions are met.

### Phase 7 — Pricing

**Operations:** Select store and SKU, enter MRP and selling price, validate against business rules, edit prices, and show history when available. Defer scheduled pricing until required.

**Consumer Android:** Display the correct variant price, MRP, and eligible savings. Handle missing prices, location changes, and a price update while the product screen is open. Use the agreed monetary representation and display rules.

**Exit:** The same SKU can show different verified prices in two stores. A missing price cannot be mistaken for a free item.

### Phase 8 — Inventory

**Operations**

- [ ] Store/SKU stock overview, opening stock, inward receipt, adjustments with reason, movement history, and low-stock filters.
- [ ] Show physical, reserved, and available quantities according to the backend model. Handle concurrent updates and uncertain write results safely.
- [ ] Add damage, expiry, batch tracking, transfer, and reconciliation according to operational requirements. Move mandatory controls before launch.

**Consumer Android:** Display variant-level availability, quantity constraints, and out-of-stock states. Refresh after a location change, return to the foreground, or explicit retry according to the freshness policy. Keep internal stock details private.

**Exit:** Receive stock, exhaust it, and replenish it from Operations. Verify each resulting shopper state on Android, including an already-open product screen. Deactivating a product must still prevent purchase after restocking.

#### Milestone 1 — Working storefront

Demonstrate the entire path with real test data: staff login → store → category → product → two variants → store price → stock inward → Android address selection → product discovery → correct price and availability. Checkout is outside this milestone.

### Phase 9 — Search and discovery

**Operations:** Maintain searchable catalog information. Add featured products, section ordering, or banners only when backend support exists.

**Consumer Android:** Add search results, suggestions where supported, category and brand filters, sorting, pagination, no-results recovery, and return-to-results scroll restoration. Cancel obsolete searches and prevent older results replacing a new query.

**Exit:** A shopper can find an eligible SKU, inspect it, return to the same result position, and change location without seeing stale results.

### Phase 10 — Cart

**Consumer Android**

- [ ] Add, increment, decrement, remove, and clear items. Show cart summary, item quantities, subtotal, and empty state.
- [ ] Handle rapid taps, failed updates, quantity limits, unavailable variants, changed prices, and interrupted connections.
- [ ] Define guest ownership and sign-in merge behavior before implementing guest persistence. Revalidate on address change and before checkout.
- [ ] Restore the current cart after app restart. Resolve conflicts using the authoritative backend cart.

**Operations:** Use price and stock changes to verify cart behavior. No additional staff cart screen is required.

**Exit:** Two devices or a concurrent stock update cannot cause the shopper to proceed on an invalid cart without an explicit resolution. Adding to cart does not imply a reservation unless the backend contract says so.

### Phase 11 — Customer profile and addresses

**Consumer Android:** Profile, contact details, saved addresses, default selection, edit/delete, labels, landmarks, delivery instructions, and address validation. Preserve unsaved input where safe.

**Operations:** Add authorized customer lookup, basic status, and limited personal information only for roles with a defined need.

**Exit:** A shopper can save and select a valid delivery address. Switching to an unsupported address blocks checkout with an actionable explanation.

### Phase 12 — Checkout and order placement

**Consumer Android:** Confirm address, revalidate serviceability, stock and cart, display backend-calculated charges and totals, select a payment method, submit once, and show confirmation or a recoverable failure. Start with cash on delivery only if approved.

**Operations:** Show incoming orders, store-scoped queue, filters, order details, status history, and acceptance or rejection with reasons where applicable.

**Critical cases:** Duplicate taps, lost response after successful submission, expired checkout, stock conflict, changed total, app termination, and account expiry. Agree on idempotency and order lookup before enabling real submissions.

**Exit:** One checkout attempt results in one identifiable order visible to the correct store. After a timeout or Android process restart, the shopper can determine its outcome before retrying.

### Phase 13 — Online payments

**Consumer Android:** Initiate payment using the approved integration. Handle external app return, cancellation, processing, success, failure, pending status, retry, and refund visibility.

**Operations:** Show authorized transaction status, payment details, failed attempts, refund initiation, history, and reconciliation status.

**Exit:** A browser redirect, Android return intent, or client callback alone cannot mark an order paid. Confirm status with the backend after interruption, including when the app was terminated. If prepaid orders are mandatory, this phase blocks the first ordering release.

#### Milestone 2 — Order-ready platform

Demonstrate address selection → search → cart → checkout → approved payment flow → order confirmation → store queue. Simulate a lost response and verify that no duplicate order or charge is created.

### Phase 14 — Fulfillment

**Operations:** Add a mobile-friendly staff queue, assignment, picking list, item verification, shortages, optional barcode input, packing checklist, dispatch readiness, cancellation, and status history.

**Consumer Android:** Show order history, details, current status, shortage communication, eligible cancellations, and supported invoice or reorder actions.

**Exit:** Staff can prepare an order for dispatch. Android displays backend-confirmed transitions. Concurrent staff actions refresh the screen and explain any conflict.

### Phase 15 — Delivery and Rider application

**Operations:** Rider onboarding and availability, delivery assignment, dispatch monitoring, reassignment, failed delivery handling, and history.

**Rider:** Decide platform and distribution before implementation. Deliver sign-in, availability, assigned jobs, pickup verification, navigation, appropriate location permissions, delivery verification, cash handling if applicable, failure reporting, and completion. Add earnings where required.

**Consumer Android:** Show delivery status, ETA if available, permitted rider details, supported tracking, delivery verification, completion, and feedback.

**Exit:** Demonstrate a successful delivery and a failed delivery with recovery. Verify that location sharing and access to customer information end at the appropriate point.

#### Milestone 3 — Quick-commerce MVP

Complete the full journey from stock receipt to confirmed delivery using the three clients. Confirm that staff can handle shortages, payment uncertainty, and failed delivery before launch.

## 6. Subsequent phases

| Phase | Operations | Consumer Android | Completion check |
| --- | --- | --- | --- |
| 16. Procurement | Suppliers, purchase orders, receipts, returns, invoices | Updated availability | Receiving a purchase updates stock exactly once. Move earlier if formal receiving is mandatory. |
| 17. Promotions | Coupons, eligibility, campaigns, banners, scheduling | Discover and apply offers | Cart and confirmed totals match backend eligibility and expiry rules. |
| 18. Support and returns | Tickets, complaints, return decisions, refunds | Report missing or damaged items and track resolution | Each case has a traceable outcome with access restricted to authorized users. |
| 19. Reporting | Sales, stock valuation, low stock, cancellations, store performance, settlements | No dedicated feature required | Report totals reconcile with approved source data and respect store scope. |
| 20. Growth | Configure approved programs | Wishlist, repeat purchases, loyalty, referrals, notifications, localization | Each addition has an agreed business outcome, consent rules, and test coverage. |

These phases are provisional. Bring required launch controls forward. For example, a paid launch needs an operational refund path even if the full support portal comes later.

## 7. Verification and release

### Test coverage

| Level | Operations web | Consumer Android |
| --- | --- | --- |
| Unit | Validation, mapping, permissions, display formatting | Screen state, mapping, selection, retry and restoration rules |
| UI | Forms, tables, keyboard access, responsive layouts | Navigation, Back behavior, text scaling, touch targets, screen reader labels |
| Integration | Authentication, store switching, writes, cache updates | Session restoration, connectivity changes, cache isolation, app backgrounding |
| Contract | Required fields, errors, pagination, authorization | Compatible response changes, older supported app versions, unknown status handling |
| End-to-end | Staff writes and order processing | Real Android shopping, checkout, payment return, delivery tracking |

### Cross-client acceptance scenarios

| ID | Action | Expected result |
| --- | --- | --- |
| E2E-01 | Staff signs in and switches stores | Only authorized store data and actions are accessible. |
| E2E-02 | Staff publishes a category and product | Android sees eligible items after refresh. |
| E2E-03 | Staff configures different prices for two stores | Changing Android address selects the correct price. |
| E2E-04 | Stock reaches zero while a product is open | Android reconciles availability; checkout rejects stale stock. |
| E2E-05 | A shopper denies location permission | Manual address selection remains usable. |
| E2E-06 | Price changes after adding an item | Updated totals are shown before purchase. |
| E2E-07 | Android loses connectivity during submission | The existing attempt is reconciled without duplicate orders. |
| E2E-08 | Android process ends during payment | The relaunched app retrieves the confirmed payment state. |
| E2E-09 | Staff picks and packs an order | The shopper sees eligible status changes in order. |
| E2E-10 | A rider completes or fails delivery | Operations and Consumer show the same confirmed outcome. |
| E2E-11 | User logs out and another user signs in | Protected data from the previous account is absent. |
| E2E-12 | An older supported Android release calls a newer backend | Supported journeys remain functional or show an agreed upgrade path. |

### Production readiness

- **Operations:** Keep lists bounded, use server-side filtering where available, load large features on demand, test narrow staff screens, and prepare independent deployment and rollback.
- **Android:** Check cold start, scrolling, image memory, slow networks, low-memory recreation, and battery impact on representative devices. Define measurable budgets after the initial baseline.
- **Distribution:** Prepare release signing, internal testing, versioning, privacy disclosures, staged rollout, crash monitoring, and a recovery plan. An installed mobile version can remain active after the backend changes; preserve compatibility for the agreed support window.
- **Security:** Verify resource ownership, session cleanup, safe error messages, redaction of sensitive information, and least-privilege access. Keep secrets out of client bundles and source control.
- **Observability:** Record application version, environment, and safe correlation identifiers. Monitor failed login, catalog load, checkout, payment, and fulfillment outcomes without recording personal or payment details.

### Definition of done for every feature

- [ ] Verified backend contract, permissions, and resource scope.
- [ ] Operator and shopper impacts reviewed; unaffected clients explicitly identified.
- [ ] Loading, empty, error, success, and recovery states implemented.
- [ ] Validation, duplicate actions, stale data, and cache refresh addressed.
- [ ] Web accessibility and Android lifecycle behavior checked where relevant.
- [ ] Unit, integration, and critical journey checks recorded with actual results.
- [ ] Module boundaries respected and no sensitive information exposed.
- [ ] Real backend integration demonstrated for the milestone.
- [ ] Documentation, outstanding risks, and release notes updated.

## 8. First implementation sequence

| Iteration | Operations web | Consumer Android | Joint demonstration |
| --- | --- | --- | --- |
| 1 | Bootstrap web client | Install Kotlin app | Both reach the same test environment |
| 2 | Staff shell and forms | Home, navigation, product previews | Review both layouts with agreed fixtures |
| 3 | Staff authentication | Guest or signed-in entry | Verify sessions and account isolation |
| 4 | Store management | Delivery location | Resolve a serviceable address |
| 5 | Category and brand management | Browse categories | Publish, refresh, deactivate |
| 6 | Product and variant editing | Listing, details, pack selection | Inspect two variants of one product |
| 7 | Price assignment | Price display | Verify store-specific prices |
| 8 | Stock inward and adjustment | Availability | Exhaust and replenish stock |

Iterations describe ordering, not calendar estimates. Estimate effort after Phase 0 identifies contract gaps and the Android device and release requirements.
