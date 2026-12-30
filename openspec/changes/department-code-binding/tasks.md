# Tasks — department-code-binding

## 1. Contracts

- [x] 1.1 Add the department-code field to the station descriptor and US/ENDO properties
- [x] 1.2 Add the internal department-by-code Feign contract and provider endpoint
- [x] 1.3 Register the new internal path behind the shared internal key
- [x] 1.4 Exempt the internal by-code path from JWT and cover it in permit-all tests

## 2. Kernel resolution

- [x] 2.1 Add the station department-code resolver with ID compatibility fallback
- [x] 2.2 Use code-resolved scope for room directory and page room-name joins
- [x] 2.3 Use code-resolved scope for create/amend room validation

## 3. Configuration

- [x] 3.1 Update US/ENDO committed config comments and local dev configs to department codes

## 4. Gate

- [x] 4.1 Add resolver fail-closed tests and run the affected backend suites
