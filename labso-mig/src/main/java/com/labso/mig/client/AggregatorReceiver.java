package com.labso.mig.client;

import java.io.IOException;
import java.net.Socket;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;

import com.labso.mig.shared.Message;
import com.labso.mig.shared.Status;
import com.labso.mig.shared.body.AssignedId;
import com.labso.mig.shared.body.ErrorBody;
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
            while (true) {
                String response = from.nextLine();
                Message responseMessage = Message.fromJson(response);
                
                switch (responseMessage.getRequestType()) {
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
}
