# RDS PostgreSQL backup and restore runbook

This runbook is a procedure, not evidence of a successful restore. The AWS infrastructure is not yet provisioned. Use a staging account for restore drills; do not overwrite production during a drill.

## Prepare

- Configure automated backups, retention, storage encryption, and deletion protection. Record the DB instance identifier, region, account, KMS key, subnet group, security groups, parameter group, secret ARN, engine version, and recovery contacts in an access-controlled inventory.
- Define RPO and RTO, monitor backup and restore failures, and perform periodic restore drills. Confirm the latest restorable time and that the required KMS keys are enabled and accessible to the restore role.
- Take a manual snapshot before risky changes. A snapshot is not a substitute for point-in-time recovery; verify backup retention and restoration access, including any cross-account or cross-region copy requirements.

## Restore drill

1. Select the DB instance and a restorable point before the incident. Note UTC time and incident scope. Restore to a **new** instance using RDS point-in-time restore or restore a selected snapshot; never reuse the source identifier. Set the private subnet group, security groups, parameter group, encryption/KMS settings and deletion protection deliberately. Do not make it publicly accessible.
2. Wait until available and verify its endpoint, encryption, engine version, network isolation and backups. Obtain credentials from the appropriate Secrets Manager secret using the approved credential rotation process; never place passwords in shell history or the runbook. A restored instance can need separate credential/secret configuration; verify it explicitly.
3. Connect from an authorized private network. Check migration history (`flyway_schema_history`), record counts and representative application data, and exercise read/write flows against the isolated restore. Measure elapsed recovery time and data loss against RTO/RPO.
4. For a real recovery, coordinate a write freeze, establish the cutover point and rollback decision, update the application endpoint and secret, deploy/restart tasks, then verify health and application behavior. Account for data written since the restore point; switching endpoints alone does not merge writes. Inform stakeholders and keep the original instance until the recovery is accepted.
5. Record the result and evidence; delete the isolated drill instance and snapshots only under the retention policy and after approval. Re-enable backups and monitoring for the recovered instance.
