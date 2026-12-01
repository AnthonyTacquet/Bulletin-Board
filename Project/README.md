# How to start
## Edit configuration
1. Make an application to start the BumpService, use bump.BumpMain as Main class
2. Make an application configuration for the ServerService and use server.ServerMain as the Main class. Enable **Allow multiple instances**; each no-argument launch starts the next available default partition.
3. Make an application to start the client.Client, enable "allow multiple instances"

# How it works
1. Start the ServerService three times. With no program arguments, the launches use three partitions and these registry ports. If an earlier run is still active, the next launch skips its occupied port and starts the next partition; stop the old processes before starting a fresh cluster.
   - first launch: partition 0 (port 1099)
   - second launch: partition 1 (port 1100)
   - third launch: partition 2 (port 1101)
   You can still pass arguments to choose the partition count, cell count, or registry port explicitly.
2. Start the BumpService
3. Start the client.Client with no arguments to connect to all three default registry ports. Alternatively, pass a comma-separated server list in partition order, followed by the cell count: `Client localhost:1099,localhost:1100,localhost:1101 100`.
4. Start two Clients
5. For each client choose a name, for example: Alice and Bob
6. For both enter 'lookup' so that they can exchange information with each other
7. Now you can send and receive message to and from each other

# Partition and recovery behavior
Cell `i` belongs to partition `i mod partitionCount`. Each server accepts only its own cells, and the client routes reads and writes to the matching server. The server list must be in partition order.

Servers keep cells in memory, so restarting one loses its data. Clients also keep their original RMI stubs and do not automatically look up a replacement server after a restart.

Reading a message removes it from the server. If the reply is lost, retrying the read will not return that already removed message; this operation is not safe to retry blindly.

The default setup is for processes on one machine. RMI also exports a separate object port in each server stub; a multi-machine deployment must advertise a reachable host and allow that port through its network configuration.


# TODO
- Make interactive TUI
   - Remember the chat history you have received before, so when entering a chat it loads the previously received messages as reference
   - At the top of the TUI (CLI) make it so that it shows who you are sending and receiving from (groupchat or private and its name) this remains static like
   - Make it feel like a chat terminal
- Pretty print receives and send with something like
  - Alice > .... (when received a chat from Alice in private channel)
  - Bob > ... (this text should show (if I am bob) when I am typing a command or message)
  - Bob@groupname > .... (when i send a message in the groupchat)
- Add timestamps to textmessages so they can be printed in order
  - Maybe also add the timestamp of the message to the the printed message in the CLI
- Receiving a message from a group or contact should follow the whole chain of messages until no new messages