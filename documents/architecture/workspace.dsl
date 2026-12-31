workspace "UrbanMove" "Shared bicycles and scooters, 100% serverless on AWS" {

    model {
        urbanmove = softwareSystem "UrbanMove" "Reservations, rides, maintenance and analytics" {
            clientApps = container "Client apps" "Users, staff and dashboard" "Astro" "Planned"
            cognito = container "User pool" "Signs people in and issues the tokens (TF-03)" "Amazon Cognito" "Planned,Cognito"
            vehicles = container "Vehicles" "Bicycles and scooters that send their readings" "Device" "Planned"
            api = container "HTTP API" "Single entry point. It has no routes yet" "API Gateway" "API Gateway"
            bus = container "Event bus" "Domain events, kept 7 days to replay them" "EventBridge" "EventBridge"

            reservations = container "Reservations" "Stops two people from reserving the same vehicle" "Java 21, Lambda" "Planned,Lambda"
            maintenanceOrders = container "Maintenance orders" "One open order per vehicle" "Java 21, Lambda" "Planned,Lambda"
            relocationOrders = container "Relocation orders" "Moves vehicles between zones" "Java 21, Lambda" "Planned,Lambda"
            availability = container "Availability" "Says which vehicles are free now" "Java 21, Lambda" "Planned,Lambda"
            rides = container "Rides" "Starts and finishes rides" "Java 21, Lambda" "Planned,Lambda"

            reservationsTable = container "Reservations table" "One item per reserved vehicle" "DynamoDB" "DynamoDB"
            maintenanceOrdersTable = container "Maintenance orders table" "Orders and one lock per vehicle" "DynamoDB" "DynamoDB"
            relocationOrdersTable = container "Relocation orders table" "Orders with their version" "DynamoDB" "DynamoDB"
            availabilityTable = container "Availability table" "Status, zone and position of each vehicle" "DynamoDB" "Planned,DynamoDB"
            ridesTable = container "Rides table" "Open rides and a copy of the zones" "DynamoDB" "Planned,DynamoDB"

            ingestEvents = container "ingest-events" "Groups events into files, without judging them" "Java 21, Lambda" "Lambda"
            validateEvents = container "validate-events" "Checks each event against its contract" "Java 21, Lambda" "Lambda"
            curateEvents = container "curate-events" "Every 5 minutes, rebuilds the days with enough new events" "Java 21, Lambda" "Lambda"
            telemetry = container "Telemetry" "Publishes each reading as an event, and warns of a low battery" "Java 21, Lambda" "Lambda"
            readingsQueue = container "Telemetry queue" "Packages of readings, for 24 hours at most, with a DLQ" "Amazon SQS" "SQS"
            curateTelemetry = container "curate-telemetry" "Every hour, rebuilds the days with new readings" "Java 21, Lambda" "Lambda"
            martBuilders = container "Mart builders" "One Lambda per mart. The only ones that write marts" "Java 21, Lambda" "Lambda"

            usersMart = container "Users mart" "Active users, and who rides or cancels the most" "Aurora Serverless, PostgreSQL" "Planned,Aurora"
            fleetMart = container "Fleet mart" "Vehicles by status, model and zone" "Aurora Serverless, PostgreSQL" "Aurora"
            bookingsMart = container "Bookings mart" "Reservations by user, and the ones that expire" "DynamoDB" "DynamoDB"
            demandMart = container "Demand mart" "Demand of each zone by hour and vehicle type" "DynamoDB" "DynamoDB"
            zonesMart = container "Zones mart" "Zones and their restrictions" "DynamoDB" "DynamoDB"
            ridesMart = container "Rides mart" "Zones joined by the rides between them" "Amazon Neptune" "Neptune"
            ordersBucket = container "Orders bucket" "Maintenance and Relocation marts, in maintenance/ and relocation/. Read with Athena" "Amazon S3, Parquet" "S3"

            lakeCatalog = container "Data catalog" "Tables of trusted/ and curated/, for events and telemetry" "AWS Glue" "Glue"
            lakeQueries = container "Athena" "Runs the SQL that the Lambdas send, and stops at 1 GB per query" "Amazon Athena" "Athena"
            lakeBucket = container "Data lake bucket" "The complete history of events and readings" "Amazon S3" "S3" {
                raw = component "raw/events/" "Every event as it arrived, by day of arrival and type" "JSON" "Zone"
                rejected = component "rejected/events/" "Events that break their contract, with what is wrong" "JSON" "Zone"
                trusted = component "trusted/events/" "Valid events, by the day they happened and type. May hold duplicates" "JSON" "Zone"
                curated = component "curated/events/" "Each event once, in day= / run= / domain=. A replaced run is deleted after an hour" "Parquet" "Zone"
                curatedTelemetry = component "curated/telemetry/" "Each reading once, in day= / run=" "Parquet" "Zone"
            }
        }

        clientApps -> cognito "Signs in" "HTTPS" "Planned"
        clientApps -> api "Calls" "HTTPS" "Planned"
        api -> cognito "Checks tokens" "JWT" "Planned"
        api -> reservations "Invokes" "" "Planned"
        api -> maintenanceOrders "Invokes" "" "Planned"
        api -> relocationOrders "Invokes" "" "Planned"
        api -> availability "Invokes" "" "Planned"
        api -> rides "Invokes" "" "Planned"

        reservations -> reservationsTable "Conditional writes" "" "Planned"
        maintenanceOrders -> maintenanceOrdersTable "Conditional writes" "" "Planned"
        relocationOrders -> relocationOrdersTable "Conditional writes" "" "Planned"
        availability -> availabilityTable "Reads and writes" "" "Planned"
        rides -> ridesTable "Reads and writes" "" "Planned"
        rides -> reservations "Turns a reservation into a ride" "" "Planned"
        reservationsTable -> bus "Publishes its events" "EventBridge Pipe"
        maintenanceOrdersTable -> bus "Publishes its events" "EventBridge Pipe"
        relocationOrdersTable -> bus "Publishes its events" "EventBridge Pipe"
        availabilityTable -> bus "Publishes its events" "EventBridge Pipe" "Planned"
        ridesTable -> bus "Publishes its events" "EventBridge Pipe" "Planned"
        bus -> reservations "Vehicles taken off the street" "SQS queue with DLQ" "Planned"
        bus -> availability "Every change of a vehicle" "SQS queue with DLQ" "Planned"
        bus -> rides "Changes of the zones" "SQS queue with DLQ" "Planned"

        bus -> ingestEvents "Delivers up to 1,000 events or 60 seconds" "SQS queue with DLQ"
        ingestEvents -> lakeBucket "Writes raw/"
        lakeBucket -> validateEvents "Announces new files in raw/" "SQS queue with DLQ"
        validateEvents -> lakeBucket "Writes trusted/ and rejected/"
        curateEvents -> lakeBucket "Counts new events and deletes replaced runs"
        curateEvents -> lakeQueries "Sends the SQL that rebuilds a day"
        curateEvents -> lakeCatalog "Points the day to its new run"
        curateEvents -> martBuilders "Starts them when a day changes"
        lakeQueries -> lakeCatalog "Finds the files of a table"
        lakeQueries -> lakeBucket "Reads trusted/ and writes curated/"

        vehicles -> api "Send packages of readings" "HTTPS, device key" "Planned"
        api -> readingsQueue "Leaves each package untouched" "SQS-SendMessage" "Planned"
        readingsQueue -> telemetry "Delivers up to 100 packages or 5 seconds"
        telemetry -> bus "Publishes TelemetryReported and VehicleBatteryLow"
        curateTelemetry -> lakeBucket "Counts new readings and deletes replaced runs"
        curateTelemetry -> lakeQueries "Sends the SQL that rebuilds a day"
        curateTelemetry -> lakeCatalog "Points the day to its new run"

        martBuilders -> lakeQueries "Reads curated/ with SQL"
        martBuilders -> usersMart "Loads" "Data API" "Planned"
        martBuilders -> fleetMart "Loads" "Data API"
        martBuilders -> bookingsMart "Loads"
        martBuilders -> demandMart "Loads"
        martBuilders -> zonesMart "Loads"
        martBuilders -> ridesMart "Loads"
        martBuilders -> ordersBucket "Writes Parquet"

        ingestEvents -> raw "Writes one file per group"
        raw -> validateEvents "Announces each new file" "SQS queue with DLQ"
        validateEvents -> trusted "Writes the valid events"
        validateEvents -> rejected "Writes the rest"
        curateEvents -> trusted "Counts new events"
        lakeQueries -> trusted "Reads every event of the day"
        lakeQueries -> curated "Writes a new run without duplicates"

        curateTelemetry -> trusted "Counts new readings"
        lakeQueries -> curatedTelemetry "Writes a new run without duplicates"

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
                    containerInstance curateTelemetry
                    containerInstance lakeBucket
                    containerInstance lakeCatalog
                    containerInstance lakeQueries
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

                deploymentNode "services/telemetry/infra" "" "Terraform, state dev/telemetry.tfstate" {
                    containerInstance readingsQueue
                    containerInstance telemetry
                }

                deploymentNode "services/availability/infra" "" "Terraform, not written yet" "Planned" {
                    containerInstance availability
                    containerInstance availabilityTable
                }

                deploymentNode "services/rides/infra" "" "Terraform, not written yet" "Planned" {
                    containerInstance rides
                    containerInstance ridesTable
                }

                deploymentNode "data-marts/infra" "" "Terraform, state dev/data-marts.tfstate" {
                    containerInstance martBuilders
                    containerInstance usersMart
                    containerInstance fleetMart
                    containerInstance bookingsMart
                    containerInstance demandMart
                    containerInstance zonesMart
                    containerInstance ordersBucket
                    deploymentNode "VPC" "Private network. Neptune cannot run without one" "Amazon VPC" {
                        containerInstance ridesMart
                    }
                }
            }

            terraform -> states "Reads and saves the states"
        }
    }

    views {
        deployment urbanmove dev "Deployment" "What each Terraform folder creates. Dashed: planned, without code yet. The other 9 services are not drawn: they have no infra/ yet." {
            include *
            autoLayout lr 300 200
        }

        component lakeBucket "DataLake" "The path of an event through the data lake. Dashed: planned, without code yet." {
            include raw rejected trusted curated
            include bus ingestEvents validateEvents curateEvents lakeQueries lakeCatalog martBuilders
            autoLayout lr 300 150
        }

        component lakeBucket "Telemetry" "The path of a reading, from the vehicle to the data lake. Dashed: planned, without code yet." {
            include raw rejected trusted curatedTelemetry
            include vehicles api readingsQueue telemetry bus ingestEvents validateEvents curateTelemetry lakeQueries lakeCatalog
            autoLayout lr 300 150
        }

        container urbanmove "DataMarts" "How the marts are built from the data lake, and the technology of each one. Dashed: planned, without code yet." {
            include curateEvents lakeBucket lakeQueries martBuilders usersMart fleetMart bookingsMart demandMart zonesMart ridesMart ordersBucket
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
            element "Aurora" {
                icon icons/aurora.png
            }
            element "Neptune" {
                icon icons/neptune.png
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
            element "SQS" {
                icon icons/sqs.png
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
