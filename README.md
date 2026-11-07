# LABSO_MIG

## Requisiti

- **Java 25** (JDK)
- **Maven**

L'unica dipendenza esterna è **Gson 2.14.0**, usata per i messaggi JSON tra nodi e aggregatore. È dichiarata nel `pom.xml` e Maven la scarica in automatico.

## Compilazione

Il progetto Maven si trova nella cartella `labso-mig/`; tutti i comandi vanno lanciati da lì.

```bash
cd labso-mig
mvn clean compile
```

## Esecuzione

Avviare prima l'aggregatore, poi uno o più nodi sensore.

Aggregatore (porta predefinita `8080`):

```bash
mvn exec:java -Paggregator
```

Nodo sensore (predefiniti `localhost 8080`):

```bash
mvn exec:java -Pclient
```

Per indicare valori diversi:

```bash
mvn exec:java -Paggregator -Dexec.args="<porta>"
mvn exec:java -Pclient -Dexec.args="<ip aggregatore> <porta>"
```

I profili equivalgono a `java Aggregator <porta>` e `java Client <ip> <porta>`.

## Documentazione

La relazione completa (architettura, scelte implementative, esempi di output) è nel file `DOCUMENTAZIONE.pdf`. I sorgenti LaTeX sono sul branch `documentazione`.
