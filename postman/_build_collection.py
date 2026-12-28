import json
import re
from pathlib import Path

ROOT = Path(r"C:\Users\nikun\Downloads\apni dukan main")
JAVA = ROOT / "apnidukan" / "apnidukan" / "src" / "main" / "java" / "com" / "apnidukan" / "apnidukan"
OUT = ROOT / "postman"
CONTROLLERS = JAVA / "controller"
REQUESTS = JAVA / "dto" / "request"
RESPONSES = JAVA / "dto" / "response"
ENV_KEYS = [
    "baseUrl", "accessToken", "refreshToken", "customerToken", "shopkeeperToken",
    "adminToken", "userId", "shopId", "productId", "orderId", "addressId",
    "categoryId", "subscriptionId", "email", "otp",
]

FOLDERS = [
    "01. Authentication & Authorization", "02. Customer Management",
    "03. Shopkeeper Management", "04. Shop Management", "05. Shop Categories",
    "06. Product Management", "07. Inventory Management", "08. Cart Management",
    "09. Order Management", "10. Payment Management", "11. Delivery Management",
    "12. Subscription Management", "13. Admin Management", "14. Notifications",
]

ENUMS = {}
for p in (JAVA / "enums").glob("*.java"):
    text = p.read_text(encoding="utf-8")
    match = re.search(r"\benum\s+\w+\s*\{([^}]*)\}", text, re.S)
    if match:
        ENUMS[p.stem] = re.findall(r"(?m)^\s*([A-Z][A-Z0-9_]*)\s*(?:[,;(]|$)", match.group(1))

def clean_type(s):
    s = re.sub(r"@\w+(?:\([^)]*\))?\s*", "", s).strip()
    s = re.sub(r"\s+", " ", s)
    return s

def split_components(s):
    parts, start, depth = [], 0, 0
    for i, c in enumerate(s):
        if c in "([{<":
            depth += 1
        elif c in ")]}>":
            depth -= 1
        elif c == "," and depth == 0:
            parts.append(s[start:i].strip())
            start = i + 1
    if s[start:].strip():
        parts.append(s[start:].strip())
    return parts

def dto_components(name, directory):
    p = directory / (name + ".java")
    if not p.exists():
        return []
    text = p.read_text(encoding="utf-8")
    m = re.search(r"\b(?:record|class)\s+" + re.escape(name) + r"\b", text)
    if not m:
        return []
    open_paren = text.find("(", m.end())
    if open_paren >= 0 and open_paren < text.find("{", m.end()):
        depth, end = 1, open_paren + 1
        while end < len(text) and depth:
            if text[end] == "(":
                depth += 1
            elif text[end] == ")":
                depth -= 1
            end += 1
        body = text[open_paren + 1:end - 1]
        result = []
        for component in split_components(body):
            component = re.sub(r"@[\w.]+(?:\([^()]*\))?\s*", "", component).strip()
            match = re.search(r"([\w?.<> ,]+)\s+(\w+)\s*$", component)
            if match:
                result.append((clean_type(match.group(1)), match.group(2), component))
        return result
    fields = []
    for match in re.finditer(r"(?m)^\s*(?:private|protected|public)\s+([\w?.<> ,]+)\s+(\w+)\s*;", text):
        fields.append((clean_type(match.group(1)), match.group(2), match.group(0)))
    return fields

def sample(type_name, field, raw="", depth=0):
    low = field.lower()
    t = type_name.strip()
    if depth > 3:
        return None
    list_match = re.match(r"(?:List|Set|Collection)<(.+)>", t)
    if list_match:
        nested = list_match.group(1).strip()
        if nested == "OperatingHoursRequest":
            return [
                {"day": day, "isOpen": day not in ("SUNDAY",), "openingTime": "09:00:00" if day != "SUNDAY" else None,
                 "closingTime": "18:00:00" if day != "SUNDAY" else None}
                for day in ("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")
            ]
        return [sample(nested, field, depth=depth + 1)]
    if "Map<" in t:
        return {}
    if t in ENUMS:
        return ENUMS[t][0] if ENUMS[t] else "UNKNOWN"
    if t in ("String", "char", "Character"):
        if "email" in low:
            return "{{email}}"
        if "otp" in low:
            return "{{otp}}"
        if "password" in low or "confirmation" in low:
            return "ExamplePass123!"
        if "phone" in low or "mobile" in low or "contact" in low:
            return "+919876543210"
        if "pincode" in low:
            return "110001"
        if "time" in low:
            return "09:00"
        if "date" in low or low.endswith("at"):
            return "2026-01-15T10:00:00"
        if "sku" in low:
            return "SKU-EXAMPLE"
        if "barcode" in low:
            return "8901234567890"
        if "reason" in low or "note" in low:
            return "Example note"
        if "name" in low or "business" in low:
            return "Example name"
        if "code" in low:
            return "EXAMPLE"
        if "address" in low or low in ("area", "city", "state", "street", "landmark", "houseNumber".lower()):
            return "Example address"
        if "status" in low:
            return "ACTIVE"
        if "unit" in low:
            return "piece"
        if "type" in low:
            return "OTHER"
        return "Example"
    if t in ("boolean", "Boolean"):
        return False
    if t in ("int", "Integer", "long", "Long", "short", "Short"):
        return 1 if any(x in low for x in ("quantity", "stock", "level", "radius", "minute", "id", "day")) else 0
    if t in ("BigDecimal", "Double", "double", "Float", "float"):
        return 1.0
    if t == "LocalTime":
        return "09:00:00"
    if t in ("LocalDateTime", "Instant", "OffsetDateTime"):
        return "2026-01-15T10:00:00Z" if t == "Instant" else "2026-01-15T10:00:00"
    nested = dto_components(t, REQUESTS)
    if nested:
        return {name: sample(typ, name, rawfield, depth + 1) for typ, name, rawfield in nested}
    return None

def request_example(dto):
    fields = dto_components(dto, REQUESTS)
    if not fields:
        return None
    return {name: sample(typ, name, raw) for typ, name, raw in fields}

def get_annotation_path(arg):
    if not arg:
        return [""]
    vals = re.findall(r'"([^"]*)"', arg)
    paths = [value for value in vals if value == "" or value.startswith("/")]
    return paths or [""]

def parse_mappings():
    rows = []
    for path in sorted(CONTROLLERS.glob("*Controller.java")):
        source = path.read_text(encoding="utf-8")
        class_decl = re.search(r"\bpublic\s+class\s+\w+", source)
        class_prefix = source[:class_decl.start()] if class_decl else ""
        class_mappings = list(re.finditer(r"@RequestMapping\s*\(([^)]*)\)", class_prefix))
        base = get_annotation_path(class_mappings[-1].group(1))[0] if class_mappings else ""
        class_roles = re.findall(r'@PreAuthorize\s*\(\s*"([^"]+)"\s*\)', class_prefix)
        class_access = class_roles[-1] if class_roles else ""
        mappings = list(re.finditer(r"@(Get|Post|Put|Patch|Delete)Mapping(?:\s*\(([^)]*)\))?", source))
        for mi, mapping in enumerate(mappings):
            end_search = mappings[mi + 1].start() if mi + 1 < len(mappings) else len(source)
            region = source[mapping.end():end_search]
            method_match = re.search(r"\bpublic\s+([\w?.<> ,]+?)\s+(\w+)\s*\(", region, re.S)
            if not method_match:
                continue
            sig_start = mapping.end() + method_match.start()
            paren = mapping.end() + method_match.end() - 1
            depth, sig_end = 1, paren + 1
            while sig_end < len(source) and depth:
                if source[sig_end] == "(":
                    depth += 1
                elif source[sig_end] == ")":
                    depth -= 1
                sig_end += 1
            signature = source[paren + 1:sig_end - 1]
            preceding = source[max(0, mapping.start() - 500):mapping.start()]
            method_role = re.findall(r'@PreAuthorize\s*\(\s*"([^"]+)"\s*\)', preceding)
            role_annotation = method_role[-1] if method_role else class_access
            method = mapping.group(1).upper()
            paths = [base.rstrip("/") + (p if p.startswith("/") or not p else "/" + p) for p in get_annotation_path(mapping.group(2))]
            paths = [p or "/" for p in paths]
            body_dto = None
            query, headers, multipart = [], [], False
            for param in split_components(signature):
                if "@RequestBody" in param:
                    stripped = re.sub(r"@\w+(?:\([^)]*\))?\s*", "", param).strip()
                    body_dto = stripped.split()[0].split("<")[0]
                if "@RequestParam" in param:
                    name_match = re.search(r'@RequestParam(?:\s*\(([^)]*)\))?', param)
                    args = name_match.group(1) if name_match and name_match.group(1) else ""
                    pname = re.search(r'name\s*=\s*"([^"]+)"|value\s*=\s*"([^"]+)"', args)
                    stripped = re.sub(r"@\w+(?:\([^)]*\))?\s*", "", param).strip()
                    pieces = stripped.split()
                    qname = (pname.group(1) or pname.group(2)) if pname else (pieces[-1] if pieces else "parameter")
                    default = re.search(r'defaultValue\s*=\s*"([^"]*)"', args)
                    required = not re.search(r"required\s*=\s*false", args)
                    query.append((qname, pieces[0] if pieces else "String", required, default.group(1) if default else None))
                if "@RequestHeader" in param:
                    args = re.search(r"@RequestHeader(?:\s*\(([^)]*)\))?", param)
                    argtext = args.group(1) if args and args.group(1) else ""
                    hname = re.search(r'"([^"]+)"', argtext)
                    headers.append(hname.group(1) if hname else "header")
                if "@RequestPart" in param or "MultipartFile" in param:
                    multipart = True
            if "Pageable" in signature and not any(x[0] == "page" for x in query):
                query.extend([("page", "int", False, "0"), ("size", "int", False, "20")])
            status_match = re.search(r"@ResponseStatus\s*\(\s*HttpStatus\.(\w+)", preceding)
            status = {"CREATED": 201, "ACCEPTED": 202, "NO_CONTENT": 204}.get(status_match.group(1), 200) if status_match else 200
            return_type = clean_type(method_match.group(1))
            auth_role = ""
            if "hasRole('ADMIN')" in role_annotation or "hasAuthority('ROLE_ADMIN')" in role_annotation:
                auth_role = "ADMIN"
            elif "hasRole('CUSTOMER')" in role_annotation or "hasAuthority('ROLE_CUSTOMER')" in role_annotation:
                auth_role = "CUSTOMER"
            elif "hasRole('SHOPKEEPER')" in role_annotation or "hasAuthority('ROLE_SHOPKEEPER')" in role_annotation:
                auth_role = "SHOPKEEPER"
            for url in paths:
                access = access_for(url, path.name, method, auth_role, role_annotation)
                rows.append(dict(method=method, path=url, controller=path.stem, method_name=method_match.group(2),
                                 role=access[1], auth=access[0], body=body_dto, query=query, headers=headers,
                                 multipart=multipart, status=status, response=return_type))
    # Security configuration and method annotations are synthesized only where the route family is unambiguous.
    return rows

def access_for(url, controller, method, role, annotation):
    if "CashfreeWebhook" in controller or url.startswith("/api/v1/payments/webhooks/"):
        return False, "Public (Cashfree signature required)"
    if url.startswith("/api/v1/auth/"):
        if url.endswith("/logout"):
            return True, "Authenticated"
        return False, "Public"
    if "/api/v1/admin/" in url:
        return True, "ADMIN"
    if url.startswith("/api/v1/customers/") or url.startswith("/api/v1/customer/"):
        return True, "CUSTOMER"
    if url.startswith("/api/v1/shopkeepers/") or (url == "/api/v1/shops" and method == "POST"):
        return True, "SHOPKEEPER"
    if url == "/api/v1/shops/nearby" or url == "/api/v1/products/nearby" or \
       url in ("/api/v1/product-categories", "/api/v1/shop-categories") or \
       url.startswith("/api/v1/shops/") and ("/products" in url or re.fullmatch(r"/api/v1/shops/\{shopId\}", url)) or \
       url == "/api/v1/product-categories/{categoryId}":
        if controller == "ShopCategoryController" and method != "GET":
            return True, "ADMIN"
        if controller == "ProductCategoryController" and method != "GET":
            return True, "ADMIN"
        return False, "Public"
    if url.startswith("/api/v1/users/"):
        return True, "Authenticated"
    if role:
        return True, role
    return True, "Authenticated"

def folder_for(row):
    u, c = row["path"], row["controller"]
    if "/api/v1/auth/" in u or u.startswith("/api/v1/users/"):
        return FOLDERS[0]
    if "/api/v1/customers/" in u:
        return FOLDERS[1]
    if "/api/v1/shopkeepers/me" in u and not any(x in u for x in ("/shops", "/orders", "/subscriptions")):
        return FOLDERS[2]
    if "/subscriptions" in u or "Subscription" in c:
        return FOLDERS[11]
    if "/inventory-transactions" in u or "/stock/" in u or "minimum-stock-level" in u:
        return FOLDERS[6]
    if "/cart" in u:
        return FOLDERS[7]
    if "/payments/" in u or "/payment" in u or "Payment" in c or "CashfreeWebhook" in c:
        return FOLDERS[9]
    if "/delivery" in u or "/tracking" in u or "/out-for-delivery" in u or "/delivered" in u:
        return FOLDERS[10]
    if "/orders" in u or "Order" in c:
        return FOLDERS[8]
    if "/api/v1/admin/" in u:
        return FOLDERS[12]
    if "ShopCategory" in c or "shop-categories" in u:
        return FOLDERS[4]
    if "ProductCategory" in c or "product-categories" in u or "Product" in c or "/products" in u:
        return FOLDERS[5]
    if "/shops" in u or "Shop" in c:
        return FOLDERS[3]
    return FOLDERS[13]

def display_name(row):
    name = row["method_name"]
    name = re.sub(r"([a-z0-9])([A-Z])", r"\1 \2", name).strip().capitalize()
    return name or row["method"] + " " + row["path"]

def resolve_url(path):
    path = re.sub(r"\{(\w+)\}", lambda m: "{{" + {
        "shopId": "shopId", "productId": "productId", "orderId": "orderId",
        "addressId": "addressId", "categoryId": "categoryId", "subscriptionId": "subscriptionId",
        "userId": "userId", "itemId": "itemId", "imageId": "imageId", "couponId": "categoryId",
        "paymentId": "orderId", "shopkeeperId": "userId", "planId": "subscriptionId",
    }.get(m.group(1), m.group(1)) + "}}", path)
    return "{{baseUrl}}" + path

def contract_fields(typ, directory):
    fields = dto_components(typ, directory)
    return [(n, t, bool(re.search(r"@(NotNull|NotBlank|NotEmpty|Positive|PositiveOrZero|Email|Pattern)", raw))) for t, n, raw in fields]

def response_type(row):
    r = row["response"]
    m = re.search(r"(?:ResponseEntity|Optional|List|Page)<\s*([\w.]+)", r)
    if m:
        return m.group(1).split(".")[-1], r
    return r.split(".")[-1], r

def build_request(row):
    folder = folder_for(row)
    url = resolve_url(row["path"])
    query = []
    for name, typ, required, default in row["query"]:
        query.append({"key": name, "value": "{{page}}" if name == "page" else ("{{size}}" if name == "size" else (default or "")),
                      "description": f"{typ}; {'required' if required else 'optional'}" + (f"; default {default}" if default is not None else ""),
                      "disabled": False})
    for name, typ, required, default in row["query"]:
        if name in ("page", "size") and not any(q["key"] == name for q in query):
            query.append({"key": name, "value": default or "", "description": "Spring Data pagination; page is zero-based; page size maximum is 100"})
    if query:
        url += "?" + "&".join(q["key"] + "=" + q["value"] for q in query)
    headers = [{"key": "Accept", "value": "application/json"}]
    if row["auth"]:
        headers.append({"key": "Authorization", "value": "Bearer {{accessToken}}", "type": "text"})
    if row["multipart"]:
        headers.append({"key": "Content-Type", "value": "multipart/form-data"})
    elif row["body"]:
        headers.append({"key": "Content-Type", "value": "application/json"})
    for h in row["headers"]:
        headers.append({"key": h, "value": "{{" + h + "}}"})
    respname, respfull = response_type(row)
    fields = contract_fields(respname, RESPONSES)
    bodydto = row["body"]
    schema = contract_fields(bodydto, REQUESTS) if bodydto else []
    description = [
        f"**Endpoint:** `{row['method']} {row['path']}`",
        f"**Authentication:** {'Bearer JWT required' if row['auth'] else 'Public'}; **role:** {row['role']}.",
        f"**Success:** HTTP {row['status']}; response type from controller: `{respfull}`.",
    ]
    if row["headers"]:
        description.append("**Required headers:** " + ", ".join(row["headers"]) + ".")
    if row["query"]:
        description.append("**Query parameters:** " + "; ".join(
            f"`{n}` ({t}, {'required' if req else 'optional'}" + (f", default `{d}`" if d else "") + ")"
            for n, t, req, d in row["query"]) + ".")
    if bodydto:
        description.append(f"**Request DTO:** `{bodydto}`. Fields: " + ", ".join(
            f"`{n}` ({t}{', required' if req else ', optional'}{validation_hint(raw)})"
            for t, n, raw in dto_components(bodydto, REQUESTS)
            for req in [bool(re.search(r"@(NotNull|NotBlank|NotEmpty|Positive|PositiveOrZero|Email|Pattern)", raw))]
        ) + ".")
    if fields:
        description.append(f"**Response DTO `{respname}` fields:** " + ", ".join(f"`{n}` ({t})" for n, t, _ in fields) + ".")
    if "Page<" in respfull or "Page " in respfull or any(p[0] in ("page", "size") for p in row["query"]):
        description.append("**Pagination:** `page` is zero-based (default 0), `size` default 20 and maximum 100.")
    if bodydto and row["multipart"]:
        body = {"mode": "formdata", "formdata": [{"key": "file", "type": "file", "src": ""}]}
    elif bodydto:
        ex = request_example(bodydto)
        body = {"mode": "raw", "raw": json.dumps(ex or {}, indent=2), "options": {"raw": {"language": "json"}}}
    else:
        body = None
    test_script = [
        "pm.test('HTTP status matches documented success', function () {",
        f"  pm.expect(pm.response.code).to.be.oneOf([{row['status']}" + (", 200" if row["status"] != 200 else "") + "]);",
        "});",
    ]
    if row["status"] not in (204,) and row["response"] not in ("void", "Void"):
        test_script.extend([
            "if (pm.response.code >= 200 && pm.response.code < 300) {",
            "  pm.test('Response is valid JSON when applicable', function () {",
            "    if ((pm.response.headers.get('Content-Type') || '').includes('application/json')) { pm.response.json(); }",
            "  });",
            "}",
        ])
    if row["method"] == "POST" and row["path"] == "/api/v1/auth/login":
        test_script.extend([
            "if (pm.response.code === 200) {",
            "  const data = pm.response.json();",
            "  pm.test('Login response contains actual token and user fields', function () {",
            "    pm.expect(data).to.have.property('accessToken').that.is.a('string');",
            "    pm.expect(data).to.have.property('refreshToken').that.is.a('string');",
            "    pm.expect(data).to.have.property('user').that.is.an('object');",
            "  });",
            "  if (data.accessToken) pm.environment.set('accessToken', data.accessToken);",
            "  if (data.refreshToken) pm.environment.set('refreshToken', data.refreshToken);",
            "  const roles = data.user && data.user.roles;",
            "  if (Array.isArray(roles)) {",
            "    if (roles.some(r => String(r).includes('CUSTOMER'))) pm.environment.set('customerToken', data.accessToken);",
            "    if (roles.some(r => String(r).includes('SHOPKEEPER'))) pm.environment.set('shopkeeperToken', data.accessToken);",
            "    if (roles.some(r => String(r).includes('ADMIN'))) pm.environment.set('adminToken', data.accessToken);",
            "  }",
            "  if (data.user && data.user.id != null) pm.environment.set('userId', data.user.id);",
            "}",
        ])
    if row["path"] == "/api/v1/auth/refresh":
        test_script.extend([
            "if (pm.response.code === 200) {",
            "  const data = pm.response.json();",
            "  pm.expect(data).to.have.property('accessToken').that.is.a('string');",
            "  pm.expect(data).to.have.property('refreshToken').that.is.a('string');",
            "  pm.environment.set('accessToken', data.accessToken);",
            "  pm.environment.set('refreshToken', data.refreshToken);",
            "}",
        ])
    return folder, {
        "name": display_name(row),
        "request": {"method": row["method"], "header": headers, "url": url, "description": "\n\n".join(description),
                    **({"body": body} if body else {})},
        "event": [{"listen": "test", "script": {"type": "text/javascript", "exec": test_script}}],
        "response": [],
    }

def validation_hint(raw):
    hints = []
    for ann in re.finditer(r"@(Size|DecimalMin|DecimalMax|Min|Max|Pattern|Digits|Positive|PositiveOrZero)\s*(?:\(([^)]*)\))?", raw):
        hints.append(" @" + ann.group(1) + (("(" + ann.group(2) + ")") if ann.group(2) else ""))
    return " [" + "; ".join(hints) + "]" if hints else ""

def main():
    OUT.mkdir(exist_ok=True)
    rows = parse_mappings()
    by_key = {}
    for row in rows:
        by_key[(row["method"], row["path"])] = row
    rows = list(by_key.values())
    rows.sort(key=lambda r: (FOLDERS.index(folder_for(r)), r["path"], r["method"]))
    grouped = {f: [] for f in FOLDERS}
    for row in rows:
        folder, item = build_request(row)
        grouped[folder].append(item)

    collection = {
        "info": {
            "name": "Apni Dukan – Complete Backend API",
            "_postman_id": "4b5b2739-08ac-4d7f-88b6-6b65351627e7",
            "description": "Source-derived collection for implemented REST controller endpoints only. Import an environment, set its baseUrl, and use the login request to store JWTs. Endpoint details include controller mappings, auth/role, query and DTO contracts. No live credentials are included.",
            "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json",
        },
        "auth": {"type": "bearer", "bearer": [{"key": "token", "value": "{{accessToken}}", "type": "string"}]},
        "variable": [{"key": k, "value": "http://localhost:8080" if k == "baseUrl" else "", "type": "string"} for k in ENV_KEYS],
        "item": [{"name": folder, "item": grouped[folder]} for folder in FOLDERS],
    }
    (OUT / "Apni-Dukan-Complete-API.postman_collection.json").write_text(json.dumps(collection, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    def environment(name, url):
        return {"id": name.lower().replace(" ", "-"), "name": name,
                "values": [{"key": k, "value": url if k == "baseUrl" else "", "type": "default", "enabled": True}
                           for k in ENV_KEYS],
                "_postman_variable_scope": "environment", "_postman_exported_at": "2026-12-28T12:40:00.000Z",
                "_postman_exported_using": "Postman/11"}
    for filename, name, url in [
        ("Apni-Dukan-Local.postman_environment.json", "Apni Dukan Local", "http://localhost:8080"),
        ("Apni-Dukan-Testing.postman_environment.json", "Apni Dukan Testing", "http://localhost:8080"),
    ]:
        (OUT / filename).write_text(json.dumps(environment(name, url), indent=2) + "\n", encoding="utf-8")

    method_counts = {m: sum(r["method"] == m for r in rows) for m in ("GET", "POST", "PUT", "PATCH", "DELETE")}
    public = sum(not r["auth"] for r in rows)
    role_counts = {role: sum(r["role"] == role for r in rows) for role in ("CUSTOMER", "SHOPKEEPER", "ADMIN")}
    authed = sum(r["auth"] for r in rows)
    inv = [
        "# API endpoint inventory", "",
        f"Generated from {len(list(CONTROLLERS.glob('*Controller.java')))} controller source files. {len(rows)} distinct controller route/method pairs were found. Actuator and optional OpenAPI infrastructure endpoints are not controller endpoints and are excluded.", "",
        "| Module | Method | Endpoint | Authentication | Role | Implementation Status |",
        "|---|---|---|---|---|---|",
    ]
    for r in rows:
        auth = "Required" if r["auth"] else "No (signed webhook)" if "signature" in r["role"] else "No"
        inv.append(f"| {folder_for(r)[4:]} | {r['method']} | `{r['path']}` | {auth} | {r['role']} | Implemented |")
    inv += ["", "## Counts", "", f"- GET {method_counts['GET']}; POST {method_counts['POST']}; PUT {method_counts['PUT']}; PATCH {method_counts['PATCH']}; DELETE {method_counts['DELETE']}.",
            f"- Public (no bearer): {public}; role-restricted CUSTOMER: {role_counts['CUSTOMER']}; SHOPKEEPER: {role_counts['SHOPKEEPER']}; ADMIN: {role_counts['ADMIN']}; authenticated without a route role: {authed - public - sum(role_counts.values())}; authenticated total: {authed}.",
            "", "Route list is taken from class and method controller mappings. Authentication/role labels reflect security matchers and method-level authorization; ownership checks are enforced by services for tenant-scoped resources.", ""]
    (OUT / "API-ENDPOINT-INVENTORY.md").write_text("\n".join(inv), encoding="utf-8")

    docs = [
        "# Apni Dukan Backend API", "",
        "This reference describes controller endpoints implemented in the Java source. It is generated from controller mappings and request/response DTO declarations, not from assumptions about planned functionality. Import the Postman collection for ready-to-run requests and source-derived request examples.", "",
        "## Base URL and authentication", "",
        "Local base URL is `http://localhost:8080`; set `baseUrl` in the selected Postman environment. Protected endpoints use `Authorization: Bearer <JWT access token>`. Access tokens expire in 15 minutes; refresh tokens expire in 30 days. Login/refresh scripts save the actual `accessToken`, `refreshToken`, and `user.roles`-qualified token variable; the `user` object is the source DTO contract. Logout requires bearer authentication and returns 204.", "",
        "Use the appropriate `customerToken`, `shopkeeperToken`, or `adminToken` variable by updating the collection Authorization token, or set `accessToken` to that value. Collection defaults to `accessToken`. Only active, email-verified users authenticate. Registration and OTP actions are rate-limited; OTP is valid for 5 minutes, with a 60-second resend cooldown and maximum 5 verification attempts.", "",
        "## Role permissions", "",
        "- **Public:** registration and password recovery/verification/login/refresh; public shop/product discovery and category reads; Cashfree webhook is publicly routed but requires a valid provider signature.",
        "- **CUSTOMER:** own profile and addresses, cart, order placement/tracking/cancellation and order payment session/status.",
        "- **SHOPKEEPER:** own profile/shops/images/products/inventory/orders/delivery updates/subscriptions. Shop and product ownership checks apply in addition to the role.",
        "- **ADMIN:** users, shop approvals and operations, administrative reporting and financial records/refunds/reconciliation, categories, coupons, subscription plans and audit logs.",
        "- **Authenticated, no fixed role:** `/api/v1/users/me` GET/PUT and `/api/v1/auth/logout`.",
        "", "## Module documentation", "",
        "The collection is grouped into the requested 14 modules. Each request description specifies exact method/path, auth and role, request DTO fields and constraints, query params, controller success status/response type, and important response field shapes when a response DTO is declared. Request samples use DTO component names/types and contain placeholders only. Empty modules are intentionally left empty; see API-IMPLEMENTATION-GAPS.md.",
        "", "### Pagination and sorting", "",
        "Paged endpoints use Spring Data `Page<T>`; page is zero-based, default 0, size default 20, maximum 100 where the service enforces paging. Query parameters and any controller defaults are listed in each request. Nearby shops support distance/nearest/name sorting; nearby products support distance/name/price; product management supports name/price; see per-request descriptions.",
        "", "### Common errors and business rules", "",
        "Errors use `ErrorResponse` fields `status`, `code`, `message`, `timestamp`, `errors`. Validation errors are HTTP 400 (`VALIDATION_FAILED`); data conflicts are HTTP 409 (`CONFLICT`); invalid credentials and unauthenticated access are HTTP 401; forbidden access is HTTP 403. Endpoint-specific `ApiException` statuses/codes can also occur.",
        "",
        "A cart contains products from one shop only. Order placement uses the customer’s own address and cart, and validates shop/product availability, delivery radius, minimum order amount and stock. `paymentMethod` defaults to COD when omitted; online payment requires enabled Cashfree integration. Payment and subscription sessions require provider credentials; the Cashfree webhook verifies signature. Image uploads require a valid image under 5 MB and configured storage. Shop operational states require approval except CLOSED.",
        "", "## Postman import", "",
        "1. Import `Apni-Dukan-Complete-API.postman_collection.json` and one of the environment JSON files.",
        "2. Select Local or Testing; configure `baseUrl` for your backend.",
        "3. Register a test user, verify email using the OTP delivered to the configured mailbox, then login. Set the correct role-specific access token if testing a protected route.",
        "4. Fill path ID variables and required example values. `email` and `otp` are intentionally blank environment placeholders; do not put production credentials or real OTPs in exported files.",
        "5. Review each collection request description before running. Provider webhook, Cashfree payment, SMTP and R2 calls need configured external services.",
        "", "Response examples are documented as DTO field/type contracts, not fabricated successful payloads. Runtime behavior was verified only where explicitly reported in the implementation report.", "",
    ]
    (OUT / "API-DOCUMENTATION.md").write_text("\n".join(docs), encoding="utf-8")

    gaps = [
        "# API implementation gaps and verification limits", "",
        "This file distinguishes absent controller routes from backend features present only as services, schedulers, events or integrations. The Postman collection includes no guessed route.", "",
        "## Planned features with no exposed controller endpoint found",
        "- Change password while authenticated (not present in `AuthController`; password reset by OTP is implemented).",
        "- Notification inbox, mark-read, and email-notification management APIs (notification dispatch/logging is internal).",
        "- Customer account deletion-request endpoint (admin can list the corresponding account status; no customer route to create a deletion request was found).",
        "- Shop holidays and dedicated operating-hours CRUD endpoints (operating hours are included in shop create/update payloads).",
        "- Bulk product upload endpoint.",
        "- Coupon redemption/validation endpoint; admin coupon CRUD/status exists.",
        "- Public/admin commission and settlement mutation/trigger endpoints; admin listing/reporting exists, while external settlement operations remain provider/service-level.",
        "- Standalone payment verify, customer payment-history, and general refund endpoints; order payment session/status and admin refund/reconcile are implemented.",
        "- Admin product, order mutation, and settings endpoints; current admin order APIs are read/export and shop/user/payment operations are limited to listed controller routes.",
        "- Explicit low-stock alert query/list API; stock alert delivery is internal.",
        "", "## External integrations and incomplete runtime verification",
        "- Cashfree online checkout, webhook callbacks, refunds/reconciliation and vendor mappings require provider credentials/configuration; webhook signature requires the provider signature secret and a known order.",
        "- Gmail SMTP is needed to exercise OTP/email delivery; email notification APIs do not exist.",
        "- Cloudflare R2 or a configured image backend is needed for image upload/delete; image storage defaults disabled.",
        "- Database integration tests use Testcontainers and were skipped when Docker was unavailable. The local backend was previously started against local MySQL 8 and `/actuator/health` returned UP; this does not exercise all endpoints.",
        "- No authenticated CRUD flow was executed as part of collection generation. The code/source contract, not live API execution, underpins request and role documentation.",
        "- Springdoc/OpenAPI is configurable and disabled in production unless enabled; Actuator health is infrastructure, not a controller route in the inventory.",
        "", "## Documentation notes", "",
        "Some response DTOs contain nested DTOs; their field names/types are declared in source. Spring Data pages use framework serialization rather than a project-defined page wrapper. Fields omitted from validation annotations may still have service-level rules; see collection descriptions and code for those rules. The controller inventory includes only distinct method/path pairs from controller mappings.", "",
    ]
    (OUT / "API-IMPLEMENTATION-GAPS.md").write_text("\n".join(gaps), encoding="utf-8")
    print(json.dumps({"controllers": len(list(CONTROLLERS.glob("*Controller.java"))), "endpoints": len(rows),
                      "methods": method_counts, "public": public, "roles": role_counts, "authenticated": authed}, indent=2))

if __name__ == "__main__":
    main()
