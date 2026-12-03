# Roles and permissions (IMPLEMENTED as below; still needs DBU confirmation)

Enforced **on the backend** for every endpoint (Spring Security route rules + method-level checks + ownership checks). The frontend only hides what a role cannot use.
Principle: least privilege and separation of duties. Anything not listed is denied.

| Capability | STUDENT | CAFE_EMPLOYEE | CAFE_MANAGER | FINANCE_EMPLOYEE | ICT_ADMIN |
|---|:-:|:-:|:-:|:-:|:-:|
| Sign in with student ID + email OTP | yes | | | | |
| Sign in with username + password + email OTP | | yes | yes | yes | yes |
| View **own** profile / eligibility / application status | yes | | | | |
| Submit **one own** application, upload own documents | yes | | | | |
| List and open applications (queue) | | yes | yes | read-only approved ones | no |
| View uploaded documents | own only | yes | yes | no | no |
| Request correction (PENDING -> CORRECTION_REQUIRED, with reason) | | yes | yes | | |
| **Approve / reject** (final decision, reason required for reject) | | **no** | **yes** | | no |
| See Cafe-sync status; **retry** failed sync | | view only | yes | | view only |
| Set bank-verification outcome (FINANCE_REVIEW / NAME_MISMATCH resolved) | | | | yes (only if DBU authorizes Finance access) | |
| View CBE account numbers | masked, own | masked | masked | full | no |
| Generate semester report (Excel / PDF) | | | yes | download submitted reports | |
| Mark report "submitted to Finance" | | | yes | | |
| Create/disable staff accounts, reset staff passwords | | | | | yes |
| Configure eligibility rules, registration periods, publish Terms versions | | | | | yes (period/terms may move to CAFE_MANAGER: confirm) |
| View audit log | | | cafe-related | | yes (all) |
| Decide on applications | | | | | **no** (separation of duties) |

Open questions for DBU: Does FINANCE_EMPLOYEE get system access at all? Who publishes Terms and sets registration periods? May ICT_ADMIN see documents? Can an employee approve in the manager's absence?
Audit logged (append-only): every staff login/failure, decision, correction request, sync attempt/retry, report generation/submission, rule/period/Terms change, account create/disable/reset, document view by staff.


## Clarifications recorded from the project owner (all implemented)
- Finance access stays configurable (`FINANCE_ACCESS_ENABLED`) until DBU confirms; when off, Finance endpoints answer 403 FEATURE_DISABLED.
- Only CAFE_MANAGER approves or rejects. CAFE_EMPLOYEE reviews and requests corrections. An employee may decide ONLY under an explicit delegation:
  granted by a manager, to an active CAFE_EMPLOYEE, valid for at most 30 days, revocable, and audited when granted, used and revoked. Denied attempts are audited too.
- ICT_ADMIN manages technical accounts and sees configuration read-only; it has no access to applications, documents or bank numbers.
- Registration periods, eligibility rules and Terms publishing belong to the policy owner, provisionally CAFE_MANAGER, subject to DBU confirmation.
- Enforcement: `SecurityConfig` route rules + role checks inside every service method + `RbacMatrixIntegrationTest` (written, not yet run).
Where the code is stricter than the table above: Finance cannot open uploaded documents; Finance sees only APPROVED applications and only SUBMITTED reports; staff with a temporary password can do nothing except change it.
