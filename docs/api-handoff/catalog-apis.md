# Catalog — Frontend API Handoff

Base URL (local): `http://localhost:8080`

## Response Envelope

Every API response uses a consistent JSON envelope:

```json
{
  "status": true,
  "data": {},
  "message": "Human-readable message.",
  "errorCode": null
}
```

---

## Storefront (Public Read APIs)

### 1. List Active Categories

`GET /api/v1/catalog/categories` — Fetch all active categories ordered by `displayOrder` and `name`. (Auth: Public)

**Dummy request**

- **Example URL:** `GET /api/v1/catalog/categories`
- **Headers:**

  ```http
  Accept: application/json
  ```

**Dummy response (200 OK)**

```json
{
  "status": true,
  "data": [
    {
      "id": "4c2c0e60-2d1b-4c5a-9b81-1e72c9f10a11",
      "parentId": null,
      "name": "Dairy & Bakery",
      "slug": "dairy-bakery",
      "description": "Fresh milk, bread, curd, and paneer",
      "imageUrl": "https://cdn.minutemart.in/categories/dairy-bakery.png",
      "displayOrder": 1,
      "status": "ACTIVE",
      "updatedAt": "2026-12-10T12:10:00Z"
    }
  ],
  "message": "Categories fetched successfully.",
  "errorCode": null
}
```

---

### 2. List Active Brands

`GET /api/v1/catalog/brands` — Fetch all active brands ordered alphabetically. (Auth: Public)

**Dummy request**

- **Example URL:** `GET /api/v1/catalog/brands`
- **Headers:**

  ```http
  Accept: application/json
  ```

**Dummy response (200 OK)**

```json
{
  "status": true,
  "data": [
    {
      "id": "8e19d1a0-5f44-4a93-9c12-9b1f02a3d4e5",
      "name": "Amul",
      "slug": "amul",
      "logoUrl": "https://cdn.minutemart.in/brands/amul.png",
      "status": "ACTIVE",
      "updatedAt": "2026-12-10T12:12:00Z"
    }
  ],
  "message": "Brands fetched successfully.",
  "errorCode": null
}
```

---

### 3. List Active Products (Paginated)

`GET /api/v1/catalog/products` — Browse active products with their active SKUs and images, optionally filtered by `categoryId` and/or `brandId`. (Auth: Public)

**Dummy request**

- **Example URL:** `GET /api/v1/catalog/products?categoryId=4c2c0e60-2d1b-4c5a-9b81-1e72c9f10a11&page=0&size=20`
- **Query parameters:**
  - `categoryId` (UUID, Optional): Filter by category ID.
  - `brandId` (UUID, Optional): Filter by brand ID.
  - `page` (Integer, Optional, default `0`): Zero-based page index.
  - `size` (Integer, Optional, default `20`, max `50`): Page size.
- **Headers:**

  ```http
  Accept: application/json
  ```

**Dummy response (200 OK)**

```json
{
  "status": true,
  "data": {
    "items": [
      {
        "id": "b1a7e2c0-7f63-4119-8a32-4410e1b9a220",
        "categoryId": "4c2c0e60-2d1b-4c5a-9b81-1e72c9f10a11",
        "brandId": "8e19d1a0-5f44-4a93-9c12-9b1f02a3d4e5",
        "name": "Amul Taaza Toned Milk",
        "slug": "amul-taaza-toned-milk",
        "description": "Fresh pasteurized toned milk",
        "productType": "FRESH",
        "manufacturer": "Gujarat Cooperative Milk Marketing Federation",
        "countryOfOrigin": "IN",
        "taxCategoryId": null,
        "status": "ACTIVE",
        "skus": [
          {
            "id": "e7f5a9d0-1b22-4c88-b671-5a9981c2e331",
            "productId": "b1a7e2c0-7f63-4119-8a32-4410e1b9a220",
            "skuCode": "AMUL-TAAZA-500ML",
            "name": "Amul Taaza Toned Milk 500 ml Pouch",
            "packQuantity": 500.000,
            "unitOfMeasure": "ML",
            "netWeight": 500.000,
            "grossWeight": 510.000,
            "shelfLifeDays": 2,
            "storageType": "CHILLED",
            "perishable": true,
            "status": "ACTIVE",
            "images": [
              {
                "id": "f21a3b4c-5d6e-4f70-8a9b-0c1d2e3f4a5b",
                "imageUrl": "https://cdn.minutemart.in/skus/amul-taaza-500ml.png",
                "altText": "Amul Taaza 500ml pouch front",
                "displayOrder": 0,
                "isPrimary": true
              }
            ],
            "updatedAt": "2026-12-10T12:15:00Z"
          }
        ],
        "createdAt": "2026-12-10T12:14:00Z",
        "updatedAt": "2026-12-10T12:14:00Z"
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 1,
    "totalPages": 1
  },
  "message": "Products fetched successfully.",
  "errorCode": null
}
```

---

### 4. Get Product Detail

`GET /api/v1/catalog/products/{slugOrId}` — Fetch a single active product by its slug or UUID along with active SKUs and images. (Auth: Public)

**Dummy request**

- **Example URL:** `GET /api/v1/catalog/products/amul-taaza-toned-milk`
- **Path variables:**
  - `slugOrId` (String): Product slug (e.g. `amul-taaza-toned-milk`) or UUID.
- **Headers:**

  ```http
  Accept: application/json
  ```

**Dummy response (200 OK)**

Returns the same `ProductResponse` object inside `data` as shown in `items[0]` above.

---

## Admin Catalog Management (`ROLE_ADMIN`)

### 5. Create Category

`POST /api/v1/admin/catalog/categories` — Create a new category. (Auth: Bearer Token, Role: `ADMIN`)

**Dummy request**

- **Example URL:** `POST /api/v1/admin/catalog/categories`
- **Headers:**

  ```http
  Accept: application/json
  Authorization: Bearer <accessToken>
  Content-Type: application/json
  ```

- **Request body:**

  ```json
  {
    "parentId": null,
    "name": "Dairy & Bakery",
    "slug": "dairy-bakery",
    "description": "Fresh milk, bread, curd, and paneer",
    "imageUrl": "https://cdn.minutemart.in/categories/dairy-bakery.png",
    "displayOrder": 1,
    "status": "ACTIVE"
  }
  ```

**Dummy response (201 Created)**

Returns `CategoryResponse` inside `data`.

---

### 6. Update Category

`PUT /api/v1/admin/catalog/categories/{categoryId}` — Update an existing category (rejects parent cycles). (Auth: Bearer Token, Role: `ADMIN`)

---

### 7. Create / Update Brand

- `POST /api/v1/admin/catalog/brands` (201 Created)
- `PUT /api/v1/admin/catalog/brands/{brandId}` (200 OK)

**Request body:**

```json
{
  "name": "Amul",
  "slug": "amul",
  "logoUrl": "https://cdn.minutemart.in/brands/amul.png",
  "status": "ACTIVE"
}
```

---

### 8. Create / Update Product

- `POST /api/v1/admin/catalog/products` (201 Created)
- `PUT /api/v1/admin/catalog/products/{productId}` (200 OK)

**Request body:**

```json
{
  "categoryId": "4c2c0e60-2d1b-4c5a-9b81-1e72c9f10a11",
  "brandId": "8e19d1a0-5f44-4a93-9c12-9b1f02a3d4e5",
  "name": "Amul Taaza Toned Milk",
  "slug": "amul-taaza-toned-milk",
  "description": "Fresh pasteurized toned milk",
  "productType": "FRESH",
  "manufacturer": "Gujarat Cooperative Milk Marketing Federation",
  "countryOfOrigin": "IN",
  "taxCategoryId": null,
  "status": "ACTIVE"
}
```

---

### 9. Create / Update Product SKU

- `POST /api/v1/admin/catalog/products/{productId}/skus` (201 Created)
- `PUT /api/v1/admin/catalog/skus/{skuId}` (200 OK)

**Request body:**

```json
{
  "skuCode": "AMUL-TAAZA-500ML",
  "name": "Amul Taaza Toned Milk 500 ml Pouch",
  "packQuantity": 500,
  "unitOfMeasure": "ML",
  "netWeight": 500,
  "grossWeight": 510,
  "shelfLifeDays": 2,
  "storageType": "CHILLED",
  "perishable": true,
  "status": "ACTIVE"
}
```

---

### 10. Add / Delete SKU Image

- `POST /api/v1/admin/catalog/skus/{skuId}/images` (201 Created) — First image is auto-marked primary; setting `isPrimary: true` demotes the previous primary image.
- `DELETE /api/v1/admin/catalog/skus/{skuId}/images/{imageId}` (200 OK) — Deleting the primary image auto-promotes the next image by `displayOrder`.

**Request body (`POST`):**

```json
{
  "imageUrl": "https://cdn.minutemart.in/skus/amul-taaza-500ml.png",
  "altText": "Amul Taaza 500ml pouch front",
  "displayOrder": 0,
  "isPrimary": true
}
```

---

### 11. Add / Delete SKU Barcode & Lookup by Barcode

- `POST /api/v1/admin/catalog/skus/{skuId}/barcodes` (201 Created)
- `DELETE /api/v1/admin/catalog/skus/{skuId}/barcodes/{barcodeId}` (200 OK)
- `GET /api/v1/admin/catalog/skus/by-barcode/{barcode}` (200 OK — returns SKU snapshot)

**Request body (`POST`):**

```json
{
  "barcode": "8901262010012",
  "barcodeType": "EAN13"
}
```

- `barcodeType`: One of `EAN13`, `EAN8`, `UPC_A`, `CODE128`, `INTERNAL`.

---

### 12. Manage Category Attribute Definitions

- `POST /api/v1/admin/catalog/categories/{categoryId}/attributes` (201 Created)
- `GET /api/v1/admin/catalog/categories/{categoryId}/attributes` (200 OK)
- `DELETE /api/v1/admin/catalog/categories/{categoryId}/attributes/{attributeId}` (200 OK — blocked if assigned to any SKU)

**Request body (`POST`):**

```json
{
  "name": "Fat Content",
  "dataType": "NUMBER",
  "unit": "%"
}
```

- `dataType`: One of `STRING`, `NUMBER`, `BOOLEAN`, `ENUM`.

---

### 13. Upsert SKU Attributes

`PUT /api/v1/admin/catalog/skus/{skuId}/attributes` — Create or update attribute values for a SKU (attributes must belong to the product's category and match `dataType`). (Auth: Bearer Token, Role: `ADMIN`)

**Request body:**

```json
{
  "attributes": [
    {
      "attributeId": "2a91c4e0-3d8b-4f12-9e54-6b7c8d9e0f11",
      "value": "3.0"
    }
  ]
}
```

---

### 14. Upsert Product Compliance

`PUT /api/v1/admin/catalog/products/{productId}/compliance` — Create or update regulatory, ingredient, allergen, and nutritional details for a product. Returned inside `compliance` on `GET /api/v1/catalog/products/{slugOrId}`. (Auth: Bearer Token, Role: `ADMIN`)

**Request body:**

```json
{
  "licenseNumber": "10012021000071",
  "ingredients": "Pasteurized Toned Milk",
  "allergens": "Contains Milk",
  "nutritionalInformation": {
    "energy": "58 kcal",
    "protein": "3.0 g",
    "fat": "3.0 g"
  },
  "storageInstructions": "Keep refrigerated at 4°C or below",
  "warnings": "Consume within 2 days of opening"
}
```

---

## Error Codes

| HTTP Status | `errorCode` | Meaning & Frontend Action |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Invalid request fields, slug format, or numeric bounds. Show inline form errors. |
| `400` | `CATEGORY_CYCLE_DETECTED` | Category cannot be assigned as its own parent or descendant. |
| `400` | `ATTRIBUTE_CATEGORY_MISMATCH` | Attribute definition does not belong to the product's category. |
| `400` | `INVALID_ATTRIBUTE_VALUE` | Attribute value does not match `NUMBER` or `BOOLEAN` definition type. |
| `401` | `UNAUTHORIZED` | Missing or invalid Bearer token on admin endpoints. |
| `403` | `FORBIDDEN` | Authenticated user does not have `ADMIN` role. |
| `404` | `CATEGORY_NOT_FOUND` | Category does not exist. |
| `404` | `PARENT_CATEGORY_NOT_FOUND` | Referenced parent category does not exist. |
| `404` | `BRAND_NOT_FOUND` | Brand does not exist. |
| `404` | `PRODUCT_NOT_FOUND` | Product not found (or not `ACTIVE` on storefront endpoints). |
| `404` | `SKU_NOT_FOUND` | SKU does not exist. |
| `404` | `SKU_IMAGE_NOT_FOUND` | SKU image does not exist for the specified SKU. |
| `404` | `SKU_BARCODE_NOT_FOUND` | SKU barcode does not exist for the specified SKU. |
| `404` | `ATTRIBUTE_DEFINITION_NOT_FOUND` | Attribute definition does not exist. |
| `409` | `CATEGORY_SLUG_EXISTS` | Category slug is already in use. |
| `409` | `BRAND_SLUG_EXISTS` | Brand slug is already in use. |
| `409` | `PRODUCT_SLUG_EXISTS` | Product slug is already in use. |
| `409` | `SKU_CODE_EXISTS` | SKU code is already in use. |
| `409` | `SKU_BARCODE_EXISTS` | Barcode is already assigned to another SKU. |
| `409` | `ATTRIBUTE_DEFINITION_EXISTS` | An attribute with this name already exists for the category. |
| `409` | `ATTRIBUTE_IN_USE` | Attribute definition is still assigned to one or more SKUs. |
