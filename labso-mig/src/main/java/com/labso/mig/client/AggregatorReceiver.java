package com.labso.mig.client;

import java.io.IOException;
import java.net.Socket;
import java.util.Scanner;

public class AggregatorReceiver implements Runnable {

    Socket socket;
    Thread sender;
    DataHandler dataHandler;

    public AggregatorReceiver(Socket s, Thread sender, DataHandler dataHandler) {
        this.socket = s;
        this.sender = sender;
        this.dataHandler = dataHandler;
    }

    @Override
    public void run() {
        try {
            Scanner from = new Scanner(this.socket.getInputStream());
            while (true) {
                String response = from.nextLine();
                System.out.println("Received: " + response);
                if (response.equals("quit")) {
                    break;
                }

                /* [TO-DO]
                aggiungere che quando si riceve la peer identity
                si inizializza il DataHandler.
                 */

            }
        } catch (IOException e) {
            System.err.println("IOException caught: " + e);
            e.printStackTrace();
        } finally {
            this.sender.interrupt();
            System.out.println("Receiver closed.");
        }
    }
}

