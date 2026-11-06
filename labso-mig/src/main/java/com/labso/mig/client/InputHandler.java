package com.labso.mig.client;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Scanner;
import java.util.Set;
import java.util.concurrent.CountDownLatch;

import com.google.gson.Gson;
import com.labso.mig.shared.Message;
import com.labso.mig.shared.RequestType;
import com.labso.mig.shared.body.Registration;
import com.labso.mig.shared.body.ResourceName;
import com.labso.mig.shared.body.ResourceNames;

public class InputHandler implements Runnable {

    private PrintWriter remote;
    private DataHandler dataHandler;
    private Gson gson = new Gson();

    private CountDownLatch serverAvailableLatch;
    private CountDownLatch initLatch;
    private CountDownLatch firstResourcesLatch;

    private int peerServerPort;

    public InputHandler(PrintWriter remote, DataHandler dataHandler) {
        this.remote = remote;
        this.dataHandler = dataHandler;
    }

    public void setServerAvailableLatch(CountDownLatch serverAvailableLatch) {
        this.serverAvailableLatch = serverAvailableLatch;
    }

    public void setInitLatch(CountDownLatch initLatch) {
        this.initLatch = initLatch;
    }

    public void setFirstResourcesLatch(CountDownLatch firstResourcesLatch) {
        this.firstResourcesLatch = firstResourcesLatch;
    }

    public void setPeerServerPort(int peerServerPort) {
        this.peerServerPort = peerServerPort;
    }

    @Override
    public void run() {
        try (Scanner userInput = new Scanner(System.in)) {
            
            //Inizializzazione del peer e comunicazione risorse prepopolate
            try {
                serverAvailableLatch.await();
                initializePeer(remote);
                initLatch.await();

                handleFirstComm(remote);
                firstResourcesLatch.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }

            boolean loop = true;
            System.out.print("> ");

            while (loop && userInput.hasNextLine()) {
                String request = userInput.nextLine().stripLeading();
                String[] requestBody = request.split("\\s+", 3);
                
                if (Thread.interrupted()) {
                    handleQuit(remote);
                    break;
                }
                
                switch(requestBody[0]) {
                    case "listdata" -> {
                        handleListdata(remote, requestBody);
                    }
                    case "listpeers" -> {
                        handleListPeers(remote);
                    }
                    case "add" -> {
                        handleAdd(remote, requestBody);
                    }
                    case "quit" -> {
                        handleQuit(remote);
                        loop = false;
                    }
                    case "download" -> {
                        handleDownload(remote, requestBody);
                    }
                    case "" -> {
                    }
                    default -> {
                        remote.println(request);
                    }
                }

                if (loop) {
                    System.out.print("> ");
                }
            }
            System.out.println("Sender closed.");
        } catch (IOException e) {
            System.err.println("IOException caught: " + e);
            e.printStackTrace();
        }
    }

    private void initializePeer(PrintWriter remote) {
        String output = 
            outputWithBody(RequestType.PEER_INITIALIZATION, new Registration(peerServerPort));
        remote.println(output);
    }

    private void handleQuit(PrintWriter remote) {
        Message quitMessage = Message.request(RequestType.QUIT);
        remote.println(quitMessage.toJson());
    } 

    private void handleFirstComm(PrintWriter remote) {
        Set<String> initialMeasurements = this.dataHandler.getLocalMeasurementsSet();
        String output =
                outputWithBody(RequestType.ADD_RESOURCES, new ResourceNames(initialMeasurements));
        remote.println(output);
    }

    private void handleListdata(PrintWriter remote, String[] requestBody) {
        final String USAGE_ERROR_MSG = "Incorrect command usage. \n"
                + "Usage: listdata <local|remote>";
        if (requestBody.length < 2) {
            System.out.println(USAGE_ERROR_MSG);
            return;
        }

        String requestType = requestBody[1];
        switch(requestType) {
            case "local" -> {
                System.out.println(dataHandler.listLocalData());
            }
            case "remote" -> {
                Message request = Message.request(RequestType.LIST_DATA);
                remote.println(request.toJson());
            }
            default -> {
                System.out.println(USAGE_ERROR_MSG);
            }
        }
    }

    private void handleListPeers(PrintWriter remote) {
        Message request = Message.request(RequestType.LIST_PEERS);
        remote.println(request.toJson());
    }

    private void handleAdd(PrintWriter remote, String[] requestBody) throws IOException {
        final String USAGE_ERROR_MSG = "Incorrect command usage. \n"
                + "Usage: add <resource name> <content>";

        if (requestBody.length < 3 || requestBody[2].isBlank()) {
            System.err.println(USAGE_ERROR_MSG);
            return;
        }

        String resourceName = requestBody[1];
        String resourceContent = requestBody[2];

        if (resourceName.equals(dataHandler.getPendingDownload())) {
            System.err.println("Cannot add or overwrite a resource currently being downloaded.");
            return;
        }

        System.out.println(dataHandler.addMeasurement(resourceName, resourceContent));

        String output = outputWithBody(RequestType.ADD_RESOURCE, new ResourceName(resourceName));
        remote.println(output);
    }

    private void handleDownload(PrintWriter remote, String[] requestBody) throws IOException {  
        if (dataHandler.getPendingDownload() != null) {
            System.out.println("Another download is already in progress.");
            return;
        }
        
        if (requestBody.length != 2 || requestBody[1].isBlank()) {
            System.out.println("Incorrect command usage. \nUsage: download <resource name>");
            return;
        }
        
        String resourceName = requestBody[1];
        
        // Ottimizzazione: se il nodo ha già la risorsa, evitiamo traffico di rete inutile
        if (dataHandler.getLocalMeasurementsSet().contains(resourceName)) {
            System.out.println("This measurement is already possessed locally.");
            return;
        }

        // Traccia la risorsa in attesa di download
        dataHandler.setPendingDownload(resourceName);
        
        // Inoltra la richiesta di download (e del token) all'Aggregatore
        String output = outputWithBody(RequestType.DOWNLOAD_REQUEST, new ResourceName(resourceName));
        remote.println(output);
        System.out.println("Request sent to aggregator, waiting for download token...");
    }


    // --- --- --- ---
    // --- Helpers ---
    // --- --- --- ---
    private String outputWithBody(RequestType requestType, Object body) {
        Message message = Message.request(requestType, body);
        return message.toJson();
    }
}


