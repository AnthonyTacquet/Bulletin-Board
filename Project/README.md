# How to start
## Edit configuration
1. Make an application to start the BumpService, use BumpMain as Main class
2. Make an application configuration for the ServerService and use ServerMain as the Main class. You can run that same configuration multiple times; each no-argument launch starts the next available default partition.
3. Make an application to start the Client, enable "allow multiple instances"

# How it works
1. Start the ServerService three times. With no program arguments, the launches use three partitions and these registry ports:
   - first launch: partition 0 (port 1099)
   - second launch: partition 1 (port 1100)
   - third launch: partition 2 (port 1101)
   You can still pass arguments to choose the partition count, cell count, or registry port explicitly.
2. Start the BumpService
3. Start the Client with no arguments to connect to all three default registry ports. Alternatively, pass a comma-separated server list in partition order, followed by the cell count: `Client localhost:1099,localhost:1100,localhost:1101 100`.
4. Start two Clients
5. For each client choose a name, for example: Alice and Bob
6. For both enter 'lookup' so that they can exchange information with each other
7. Now you can send and receive message to and from each other

# Idea on how to make the partitions work
## Problem
We have multiple instances of the ServerService each having a different "partition"

Clients have to access the cell in a ServerService but should also access the correct "partition"

Cell `i` belongs to partition `i mod partitionCount`. Each server accepts writes and reads only for its own cells. The client routes each operation to that partition. The server list must be ordered by partition index.

The current servers keep data in memory. Restarting a server therefore does not restore its previous cells; persistence or replication is a separate feature.

-> Take a closer look at lab session 3?
