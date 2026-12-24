# Tasks

## 1. API and panel scope

- [x] 1.1 Add failing API-client tests for personal tree/content/save endpoints
- [x] 1.2 Add failing TemplatePanel tests for 公共/个人 tabs, personal tree rendering, and personal apply calls
- [x] 1.3 Implement the personal typed clients and scope-aware panel; make tests green

## 2. Save-template action

- [x] 2.1 Add failing workbench tests for the save modal: prefill, folder options, structured/prose payload, success refresh, and ApiError display
- [x] 2.2 Wire the no-op 存模板 button and collapsed-menu item to the modal; make tests green

## 3. Regression and verification

- [x] 3.1 Run affected frontend tests and build; redirect output to a log and record exit code + counts
- [x] 3.2 Update the coordination registry after frontend verification (registry rows = verified)

## Workflow follow-up

- Backend verification must precede user-facing API wiring.
