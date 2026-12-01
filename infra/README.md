# Infrastructure (work in progress)

Do not apply this configuration yet. The infrastructure is incomplete and has not been validated or planned. The existing files provide a remote-state bootstrap, a two-AZ network with a single NAT gateway, and a private RDS module. ECS, load balancing, frontend hosting, SES, and the environment compositions still need to be implemented and verified.

The bootstrap uses local state initially. After creating its resources, secure and retain that state separately; it is needed to manage the state bucket and lock table. Never place application state or plan files in source control. The bucket has versioning and encryption; DynamoDB provides the requested locking mechanism. HashiCorp now deprecates DynamoDB state locking in favor of S3 lockfiles, so a migration strategy is needed before upgrading to a version that removes it.

The network's single NAT gateway reduces fixed cost, but an outage in its availability zone interrupts outbound access for both private subnets. Production availability requirements may justify one NAT gateway per AZ. The RDS module uses RDS-managed Secrets Manager credentials and a private security group; the ECS execution role will need access to the resulting secret ARN.

Before a real plan or deployment, provision an AWS account and credentials, select regions and unique state bucket names, and arrange a domain and DNS, ACM certificates for CloudFront in `us-east-1` and for the ALB in its region, SES identity verification and production sending access, SMTP credentials, and a backend image in ECR. The frontend currently defaults to `http://localhost:8080` when `VITE_API_URL` is empty, so same-origin `/api` routing also requires a frontend configuration change before deployment.

No cost estimate is supplied yet: it must reflect the completed sizing, region, traffic, NAT processing, and database availability choices. No apply was run.
