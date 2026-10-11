package com.labso.mig.client;

import java.io.IOException;
import java.net.Socket;
import java.util.Scanner;

public class AggregatorReceiver implements Runnable {

    Socket socket;
    Thread sender;

    public AggregatorReceiver(Socket s, Thread sender) {
        this.socket = s;
        this.sender = sender;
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

