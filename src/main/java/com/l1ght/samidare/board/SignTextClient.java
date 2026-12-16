package com.l1ght.samidare.board;

public final class SignTextClient {
    public static void open(SignTextPackets.Open payload) {
        com.l1ght.samidare.client.BoardEditor.open(payload);
    }
    private SignTextClient() {}
}
