# Bulletin Board

Run the commands from the repository root. Both setups run three board partitions and 20 bots. Each bot pairs with another bot through `bot-bump` and exchanges numbered messages. The manual clients use a separate `bump` instance so you can pair Alice and Bob while bots are chatting.

## Docker Compose

Start Docker Desktop with Linux containers, then run:

```sh
docker compose up -d --build
docker compose ps
docker compose logs -f bot
```

Once bots are exchanging messages, open two terminals. In **each** terminal run:

```sh
docker compose run --rm manual
```

Follow the conversation below. Stop the setup with `docker compose down`.

## Kubernetes

These commands use a local [kind](https://kind.sigs.k8s.io/) cluster. Install Docker, kind and kubectl first. Create the cluster once, build the image and load it into the cluster:

```sh
kind create cluster --name bulletin
docker build -t bulletin-board:demo .
kind load docker-image bulletin-board:demo --name bulletin
kubectl --context kind-bulletin apply -f kubernetes.yaml
kubectl --context kind-bulletin rollout status statefulset/board
kubectl --context kind-bulletin get pods
kubectl --context kind-bulletin logs deployment/bot --tail=10
```

Bots may restart while the registries come online. Once bots are chatting, run the first command in one terminal and the second in another:

```sh
kubectl --context kind-bulletin run alice --rm -it --restart=Never --image=bulletin-board:demo --env=BUMP_HOST=bump -- Client board-0.board:1099,board-1.board:1099,board-2.board:1099
kubectl --context kind-bulletin run bob --rm -it --restart=Never --image=bulletin-board:demo --env=BUMP_HOST=bump -- Client board-0.board:1099,board-1.board:1099,board-2.board:1099
```

## Manual conversation

1. Enter `Alice` in the first terminal and `Bob` in the second.
2. Enter `lookup` in both terminals within 60 seconds. Each client should print the other's name.
3. In Alice's terminal enter `send Bob Hello Bob`. In Bob's terminal enter `receive Alice`.
4. Bob can reply with `send Alice Hello Alice`. Alice reads it with `receive Bob`.
5. Enter `exit` in both terminals. For Kubernetes, remove the demo cluster with `kind delete cluster --name bulletin`.

Messages and contact keys live in memory. Start a fresh demo after a partition or paired client fails. For running the Java programs directly, see [the project instructions](Project/README.md).
