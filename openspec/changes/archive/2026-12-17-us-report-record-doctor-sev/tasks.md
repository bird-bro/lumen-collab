# Tasks

## 1. Schema and persistence

- [x] 1.1 Add `V72__us_report_record_doctor.sql`: `us_report.record_by integer NULL`.
- [x] 1.2 Add conditional mapper SQL for record-doctor selection, submit fallback, and abandon
      clearing (never modify existing mapper methods).

## 2. Directory and service

- [x] 2.1 Add the internal enabled-user directory provider + Feign method and fallback.
- [x] 2.2 Add `recordBy`/`recordByName`/`signedByName` to `ReportInstanceView` and the resolver-aware
      view assembly overload.
- [x] 2.3 Implement `GET /record-doctor-options` and owner/stage-guarded
      `PUT /{orderId}/record-doctor` with validation and `SET_RECORD_DOCTOR` operation logging.

## 3. Lifecycle and print

- [x] 3.1 Apply submit fallback, abandon clearing, and reopen preservation.
- [x] 3.2 Fill print signing `recordDoctor`/`recordDoctorSig` from `record_by`.

## 4. Verification

- [x] 4.1 Add `UsReportRecordDoctorApiTests`: options, owner success, non-owner refusal, signed
      refusal, submit explicit/fallback, abandon clearing, reopen preservation, print payload.
- [x] 4.2 Run the new suite and listed regressions; report exit code and counts.
