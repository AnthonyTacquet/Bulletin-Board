# How to start
## Edit configuration
1. Make an application to start the BumpService, use BumpMain as Main class
2. Make an application to start the ServerService, use ServerMain as Main class
3. Make an application to start the Client, enable "allow multiple instances"

# How it works
1. Start the ServerService
2. Start the BumpService
3. Start two Clients
4. For each client choose a name, for example: Alice and Bob
5. For both enter 'lookup' so that they can exchange information with each other
6. Now you can send and receive message to and from each other

# Idea on how to make the partitions work
## Problem
We have multiple instances of the ServerService each having a different "partition"

Clients have to access the cell in a ServerService but should also access the correct "partition"

When a partition should fail, a new ServerService should start using the same data as previous failed partition

-> Take a closer look at lab session 3?