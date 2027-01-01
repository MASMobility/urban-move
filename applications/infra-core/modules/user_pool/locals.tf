locals {
  roles = {
    users = "End users"
    staff = "Maintenance and field crews"
    admin = "Administration: accounts, zones and fleet"
  }

  # An empty list would mean "every attribute", so the client that logs in may write only one that nobody reads.
  unused_attribute = "nickname"
}
