workspace "UrbanMove" "Shared bicycles and scooters, 100% serverless on AWS" {

    model {
        person = person "Person" "User, staff or admin"

        urbanmove = softwareSystem "UrbanMove" "Reservations, rides, maintenance and analytics" {
            clientApps = container "Client apps" "Users, staff and dashboard" "Astro" "Planned"
            cognito = container "User pool" "Signs people in and issues the tokens (TF-03)" "Amazon Cognito" "Cognito"
            api = container "HTTP API" "Single entry point" "API Gateway" "API Gateway"
            bus = container "Event bus" "Domain events, kept 7 days to replay them" "EventBridge" "EventBridge"

            identity = container "Identity" "Sign-up, login with MFA, passwords and roles, on top of the user pool" "Java 21, Lambda" "Lambda"
            reservations = container "Reservations" "Stops two people from reserving the same vehicle" "Java 21, Lambda" "Planned,Lambda"
            maintenanceOrders = container "Maintenance orders" "One open order per vehicle" "Java 21, Lambda" "Planned,Lambda"
            relocationOrders = container "Relocation orders" "Moves vehicles between zones" "Java 21, Lambda" "Planned,Lambda"

            reservationsTable = container "Reservations table" "One item per reserved vehicle" "DynamoDB" "DynamoDB"
            maintenanceOrdersTable = container "Maintenance orders table" "Orders and one lock per vehicle" "DynamoDB" "DynamoDB"
            relocationOrdersTable = container "Relocation orders table" "Orders with their version" "DynamoDB" "DynamoDB"

            ingestEvents = container "ingest-events" "Groups events into files, without judging them" "Java 21, Lambda" "Lambda"
            validateEvents = container "validate-events" "Checks each event against its contract" "Java 21, Lambda" "Lambda"
            curateEvents = container "curate-events" "Every 5 minutes, rebuilds the days with enough new events" "Java 21, Lambda" "Lambda"
            buildAnalytics = container "build-analytics" "Refreshes the analytical marts (TF-10)" "Java 21, Lambda" "Planned,Lambda"

            lakeCatalog = container "Data catalog" "Tables trusted_events and curated_events" "AWS Glue" "Glue"
            lakeQueries = container "Query workgroup" "Runs SQL on the lake and stops at 1 GB per query" "Amazon Athena" "Athena"
            lakeBucket = container "Data lake bucket" "The complete history of events" "Amazon S3" "S3" {
                raw = component "raw/events/" "Every event as it arrived, by day of arrival and type" "JSON" "Zone"
                rejected = component "rejected/events/" "Events that break their contract, with what is wrong" "JSON" "Zone"
                trusted = component "trusted/events/" "Valid events, by the day they happened and type. May hold duplicates" "JSON" "Zone"
                curated = component "curated/events/" "Each event once, in day= / run= / domain=. A replaced run is deleted after an hour" "Parquet" "Zone"
            }
        }

        person -> clientApps "Uses" "" "Planned"
        clientApps -> api "Calls" "HTTPS" "Planned"
        api -> cognito "Gets the public keys to check the tokens by itself" "HTTPS"
        api -> identity "Invokes"
        identity -> cognito "Signs people in"
        cognito -> identity "Calls it when an account is confirmed and before issuing a token" "Cognito trigger"
        identity -> bus "Announces new accounts"
        api -> reservations "Invokes" "" "Planned"
        api -> maintenanceOrders "Invokes" "" "Planned"
        api -> relocationOrders "Invokes" "" "Planned"

        reservations -> reservationsTable "Conditional writes" "" "Planned"
        maintenanceOrders -> maintenanceOrdersTable "Conditional writes" "" "Planned"
        relocationOrders -> relocationOrdersTable "Conditional writes" "" "Planned"
        reservationsTable -> bus "Publishes its events" "EventBridge Pipe"
        maintenanceOrdersTable -> bus "Publishes its events" "EventBridge Pipe"
        relocationOrdersTable -> bus "Publishes its events" "EventBridge Pipe"

        bus -> ingestEvents "Delivers up to 1,000 events or 60 seconds" "SQS queue with DLQ"
        ingestEvents -> lakeBucket "Writes raw/"
        lakeBucket -> validateEvents "Announces new files in raw/" "SQS queue with DLQ"
        validateEvents -> lakeBucket "Writes trusted/ and rejected/"
        curateEvents -> lakeBucket "Counts new events and deletes replaced runs"
        curateEvents -> lakeQueries "Sends the SQL that rebuilds a day"
        curateEvents -> lakeCatalog "Points the day to its new run"
        curateEvents -> buildAnalytics "Starts it when a day changes" "" "Planned"
        lakeQueries -> lakeCatalog "Finds the files of a table"
        lakeQueries -> lakeBucket "Reads trusted/ and writes curated/"

        ingestEvents -> raw "Writes one file per group"
        raw -> validateEvents "Announces each new file" "SQS queue with DLQ"
        validateEvents -> trusted "Writes the valid events"
        validateEvents -> rejected "Writes the rest"
        curateEvents -> trusted "Counts new events"
        lakeQueries -> trusted "Reads every event of the day"
        lakeQueries -> curated "Writes a new run without duplicates"

        dev = deploymentEnvironment "dev" {
            deploymentNode "Computer of one person" "" "Windows, macOS or Linux" {
                terraform = infrastructureNode "Terraform" "One apply per folder, infra-core first" "Terraform CLI"
            }

            deploymentNode "Browser" "" "" "Planned" {
                containerInstance clientApps
            }

            deploymentNode "AWS account of the same person" "" "AWS Emulator, AWS Academy or AWS" {
                infrastructureNode "LabRole" "Only in AWS Academy, and not created by us. Elsewhere each Lambda gets its own role" "IAM role" "IAM"

                deploymentNode "infra-core/bootstrap" "" "Terraform, state kept on the computer" {
                    states = infrastructureNode "State bucket" "One state file per folder, with S3 locking" "Amazon S3" "S3"
                }

                deploymentNode "infra-core/envs/dev" "" "Terraform, state dev/terraform.tfstate" {
                    containerInstance api
                    containerInstance bus
                    infrastructureNode "Parameters" "Secrets, and the shared names that every other infra/ reads" "SSM Parameter Store" "Systems Manager"
                    infrastructureNode "Jars bucket" "The code of every Lambda" "Amazon S3" "S3"
                    infrastructureNode "Alarms topic" "Told when a message reaches a DLQ" "Amazon SNS" "SNS"
                    containerInstance cognito
                }

                deploymentNode "data-lake/infra" "" "Terraform, state dev/data-lake.tfstate" {
                    containerInstance ingestEvents
                    containerInstance validateEvents
                    containerInstance curateEvents
                    containerInstance lakeBucket
                    containerInstance lakeCatalog
                    containerInstance lakeQueries
                }

                deploymentNode "services/identity/infra" "" "Terraform, state dev/identity.tfstate" {
                    containerInstance identity
                }

                deploymentNode "services/reservations/infra" "" "Terraform, state dev/reservations.tfstate" {
                    containerInstance reservations
                    containerInstance reservationsTable
                }

                deploymentNode "services/maintenance-orders/infra" "" "Terraform, state dev/maintenance-orders.tfstate" {
                    containerInstance maintenanceOrders
                    containerInstance maintenanceOrdersTable
                }

                deploymentNode "services/relocation-orders/infra" "" "Terraform, state dev/relocation-orders.tfstate" {
                    containerInstance relocationOrders
                    containerInstance relocationOrdersTable
                }
            }

            terraform -> states "Reads and saves the states"
        }
    }

    views {
        deployment urbanmove dev "Deployment" "What each Terraform folder creates. Dashed: planned, without code yet. The other 11 services have no infra/ yet." {
            include *
            autoLayout lr 300 150
        }

        component lakeBucket "DataLake" "The path of an event through the data lake. Dashed: planned, without code yet." {
            include *
            include bus lakeCatalog buildAnalytics
            autoLayout lr 300 150
        }

        dynamic urbanmove "IdentityLogin" "How a person logs in, and why the token only works with our API." {
            person -> clientApps "Writes email and password"
            clientApps -> api "POST /identity/login"
            api -> identity "Sends email and password"
            identity -> cognito "Is the password right?"
            identity -> api "MFA_CODE: the code is missing"
            api -> clientApps "Asks for the code"
            person -> clientApps "Writes the code of the authenticator app"
            clientApps -> api "POST /identity/login/mfa"
            api -> identity "Sends the code"
            identity -> cognito "Is the code right?"
            cognito -> identity "Calls our Lambda, which removes the permission to use Cognito directly"
            identity -> api "Token"
            api -> clientApps "Token that only works with our API"
            autoLayout lr 300 150
        }

        dynamic urbanmove "IdentityPassword" "How a person changes the password without touching Cognito." {
            person -> clientApps "Writes the current password and the new one"
            clientApps -> api "PUT /identity/password, with the token"
            api -> identity "Only if the token is valid, which it checks by itself"
            identity -> cognito "Is the current password right?"
            identity -> cognito "Saves the new one"
            identity -> cognito "Closes every session"
            autoLayout lr 300 150
        }

        styles {
            element "Element" {
                shape RoundedBox
            }
            element "Zone" {
                shape Folder
            }
            element "Cognito" {
                icon icons/cognito.png
            }
            element "API Gateway" {
                icon icons/api-gateway.png
            }
            element "EventBridge" {
                icon icons/eventbridge.png
            }
            element "Lambda" {
                icon icons/lambda.png
            }
            element "DynamoDB" {
                icon icons/dynamodb.png
            }
            element "Glue" {
                icon icons/glue.png
            }
            element "Athena" {
                icon icons/athena.png
            }
            element "S3" {
                icon icons/s3.png
            }
            element "IAM" {
                icon icons/iam.png
            }
            element "Systems Manager" {
                icon icons/systems-manager.png
            }
            element "SNS" {
                icon icons/sns.png
            }
            element "Planned" {
                border Dashed
            }
            relationship "Relationship" {
                style Solid
            }
            relationship "Planned" {
                style Dashed
            }
        }
    }
}
