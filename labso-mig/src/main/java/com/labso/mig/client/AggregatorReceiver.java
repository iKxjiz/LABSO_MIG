package com.labso.mig.client;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;

import com.labso.mig.shared.Message;
import com.labso.mig.shared.RequestType;
import com.labso.mig.shared.Status;
import com.labso.mig.shared.body.AssignedId;
import com.labso.mig.shared.body.DownloadSource;
import com.labso.mig.shared.body.ErrorBody;
import com.labso.mig.shared.body.PeerAddress;
import com.labso.mig.shared.body.PeerList;
import com.labso.mig.shared.body.RemoteResources;

public class AggregatorReceiver implements Runnable {

    private Socket socket;
    private Thread sender;
    private DataHandler dataHandler;

    private CountDownLatch initLatch;
    private CountDownLatch firstResourcesLatch;

    public AggregatorReceiver(Socket s, Thread sender, DataHandler dataHandler) {
        this.socket = s;
        this.sender = sender;
        this.dataHandler = dataHandler;
    }

    public void setInitLatch(CountDownLatch initLatch) {
        this.initLatch = initLatch;
    }
    
    public void setFirstResourcesLatch(CountDownLatch firstResourcesLatch) {
        this.firstResourcesLatch = firstResourcesLatch;
    }

    @Override
    public void run() {
        try (Scanner from = new Scanner(this.socket.getInputStream())) {
            boolean running = true;
            while (running && from.hasNextLine()) {
                String response = from.nextLine();
                Message responseMessage = Message.fromJson(response);
                
                switch (responseMessage.getRequestType()) {
                    case null -> {
                        handleError(responseMessage);
                    }
                    case PEER_INITIALIZATION -> {
                        handlePeerInitialization(responseMessage);
                    }
                    case ADD_RESOURCES -> {
                        handleAddResources(responseMessage);
                    }
                    case ADD_RESOURCE -> {
                        handleAddResource(responseMessage);
                    }
                    case LIST_DATA -> {
                        handleListData(responseMessage);
                    }
                    case LIST_PEERS -> {
                        handleListPeersResponse(responseMessage);
                    }
                    case DOWNLOAD_REQUEST -> {
                        handleDownloadRequestResponse(responseMessage);
                    }
                    case DOWNLOAD_FAILED -> {
                        handleDownloadFailedResponse(responseMessage);
                    }
                    case DOWNLOAD_DONE -> {
                        if (responseMessage.getStatus() == Status.OK) {
                            System.out.println("Token rilasciato con successo. Download completato.");
                        }
                    }
                    case QUIT -> {
                        if (responseMessage.getStatus() == Status.OK){
                            System.out.println("Disconnessione confermata dall'Aggregatore. Arresto in corso...");
                            running = false;
                        }
                    }
                    default -> {
                    }
                }
            }
        } catch (IOException e) {
            System.err.println("IOException caught: " + e);
            e.printStackTrace();
        } finally {
            this.sender.interrupt();
            System.out.println("Receiver closed.");
        }
    }

    private void handleError(Message responseMessage) {
        if (responseMessage.getStatus() == Status.ERROR) {
            String errorMsg = responseMessage.getBody(ErrorBody.class).message();
            System.err.println(errorMsg);
        } else {
            System.err.println("Received message with unknown or missing request type");
        }
    }

    private void handlePeerInitialization(Message responseMessage) throws IOException{
        if (responseMessage.getStatus() == Status.OK) {
            AssignedId assignedId = responseMessage.getBody(AssignedId.class);
            String peerId = assignedId.peerId();
            dataHandler.initialize(peerId);
            initLatch.countDown();
        } else if (responseMessage.getStatus() == Status.ERROR) {
            String errorMsg = responseMessage.getBody(ErrorBody.class).message();
            throw new IOException(errorMsg);
        }
    }

    private void handleAddResources(Message responseMessage) throws IOException {
        if (responseMessage.getStatus() == Status.OK) {
            firstResourcesLatch.countDown();
        } else if (responseMessage.getStatus() == Status.ERROR) {
            String errorMsg = responseMessage.getBody(ErrorBody.class).message();
            throw new IOException(errorMsg);
        }
    }

    private void handleAddResource(Message responseMessage) throws IOException {
        final String MSG_OK = "Resource added to both Aggregator and Peer successfully";
        final String MSG_ALRP = "Resource was already present in the Aggregator," +
                                "locally overwritten successfully";

        switch (responseMessage.getStatus()) {
            case OK -> {
                System.out.println(MSG_OK);
            }
            case ALREADY_PRESENT -> {
                System.out.println(MSG_ALRP);
            }
            case ERROR -> {
                String errorMsg = responseMessage.getBody(ErrorBody.class).message();
                throw new IOException(errorMsg); //da capire se è necessario qua, forse no
            }
            default -> {
            }
        }
    }

    private void handleListData(Message responseMessage) throws IOException {
        if (responseMessage.getStatus() == Status.OK) {
            RemoteResources remoteResources = 
                        responseMessage.getBody(RemoteResources.class);
            Map<String, List<String>> remoteResMap = remoteResources.resources();

            StringBuilder output = new StringBuilder("Resources \n");
            for (String resource: remoteResMap.keySet()) {
                output.append("- ").append(resource).append(": ");
                List<String> peersList = remoteResMap.get(resource);
                for (String peer: peersList) {
                    output.append(peer).append(", ");
                }
                output.append("\n");
            }

            System.out.println(output.toString());
        }
    }

    private void handleListPeersResponse(Message responseMessage) {
        if (responseMessage.getStatus() == Status.OK) {
            PeerList peerListBody = responseMessage.getBody(PeerList.class);
            List<PeerAddress> peers = peerListBody.peers();
            
            if (peers.isEmpty()) {
                System.out.println("Nessun altro peer connesso alla rete.");
            } else {
                StringBuilder output = new StringBuilder("Peer connessi:\n");
                for (PeerAddress peer : peers) {
                    output.append("- ").append(peer.id())
                        .append(" (IP: ").append(peer.ip())
                        .append(", Porta: ").append(peer.port()).append(")\n");
                }
                System.out.print(output.toString());
            }
        } else {
            String errorMsg = responseMessage.getBody(ErrorBody.class).message();
            System.err.println("Errore durante la richiesta dei peer: " + errorMsg);
        }
    }

    private void handleDownloadRequestResponse(Message responseMessage) throws IOException {
        if (responseMessage.getStatus() == Status.OK) {
            // L'Aggregatore ci ha fornito il token e il peer target
            DownloadSource source = responseMessage.getBody(DownloadSource.class);
            System.out.println("Token ricevuto. Connessione a " + source.peer().id() + "...");
            
            // Tentiamo il download P2P
            executeP2PDownload(source, responseMessage);
            
        } else if (responseMessage.getStatus() == Status.NOT_AVAILABLE) {
            System.out.println("Download annullato: nessun peer disponibile possiede questa risorsa.");
        } else {
            String errorMsg = responseMessage.getBody(ErrorBody.class).message();
            System.err.println("Errore richiesta download: " + errorMsg);
            dataHandler.setPendingDownload(null); // Reset, ripartenza pulita
        }
    }

    private void executeP2PDownload(DownloadSource source, Message originalMessage) {
        String targetIp = source.peer().ip();
        int targetPort = source.peer().port();
        
        // Recuperiamo il nome della risorsa richiesta dalla variabile condivisa
        String resourceName = dataHandler.getPendingDownload();
        if (resourceName == null) {
            System.err.println("Nessun download in attesa.");
            return;
        }

        try (
            // Connessione P2P Diretta
            Socket p2pSocket = new Socket(targetIp, targetPort);
            Scanner p2pIn = new Scanner(p2pSocket.getInputStream());
            PrintWriter p2pOut = new PrintWriter(p2pSocket.getOutputStream(), true)
        ) {
            System.out.println("Connesso al peer " + source.peer().id() + ". Richiesta dati in corso...");
            
            // Inviamo la richiesta al peer (il nome della risorsa)
            p2pOut.println(resourceName);
            
            if (p2pIn.hasNextLine()) {
                String downloadedContent = p2pIn.nextLine();
                
                // Opzionale: gestisci il caso in cui il peer risponda che la risorsa non è più presente
                if (downloadedContent.equals("NOT_FOUND") || downloadedContent.isBlank()) {
                    throw new IOException("Il peer target non possiede più la risorsa.");
                }

                // Salvataggio Locale
                dataHandler.addMeasurement(resourceName, downloadedContent);
                System.out.println("Risorsa scaricata e salvata con successo!");
                
                // Resettiamo il download in sospeso
                dataHandler.setPendingDownload(null);

                // Rilascio del Token (Successo)
                sendToAggregator(Message.request(RequestType.DOWNLOAD_DONE));
            } else {
                throw new IOException("Il peer non ha inviato dati.");
            }

        } catch (IOException e) {
            System.err.println("Errore P2P verso " + source.peer().id() + ": " + e.getMessage());
            // Gestione del Fallimento (Fallback)
            System.out.println("Notifico l'Aggregatore del fallimento per tentare con un altro nodo...");
            sendToAggregator(Message.request(RequestType.DOWNLOAD_FAILED));
        }
    }
    
    // Metodo di utilità per inviare messaggi all'Aggregatore da questo thread
    private void sendToAggregator(Message message) {
        try {
            PrintWriter out = new PrintWriter(this.socket.getOutputStream(), true);
            out.println(message.toJson());
        } catch (IOException e) {
            System.err.println("Impossibile inviare messaggio all'Aggregatore: " + e.getMessage());
        }
    }

    private void handleDownloadFailedResponse(Message responseMessage) throws IOException {
        // Se arriviamo qui, significa che avevamo inviato un DOWNLOAD_FAILED e l'Aggregatore
        // ci ha proposto un *nuovo* nodo. La struttura della risposta è la stessa di DOWNLOAD_REQUEST.
        System.out.println("Ricevuto peer alternativo dall'Aggregatore, riprovo...");
        handleDownloadRequestResponse(responseMessage);
    }
}