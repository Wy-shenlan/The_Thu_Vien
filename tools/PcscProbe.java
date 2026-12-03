import java.util.HexFormat;

import javax.smartcardio.Card;
import javax.smartcardio.CardException;
import javax.smartcardio.CardTerminal;
import javax.smartcardio.CommandAPDU;
import javax.smartcardio.ResponseAPDU;
import javax.smartcardio.TerminalFactory;

class PcscProbe {
    private static final String READER = "JAVACOS Virtual Contact Reader 0";
    private static final String SELECT = "00A4040006F04C49420001";
    private static final String GET_STATUS = "800400000B";
    private static final HexFormat HEX = HexFormat.of().withUpperCase();

    public static void main(String[] args) throws Exception {
        String protocol = args.length == 0 ? "*" : args[0];
        var factory = TerminalFactory.getInstance("PC/SC", null);
        var terminals = factory.terminals().list();
        for (CardTerminal terminal : terminals) {
            System.out.println("Reader: " + terminal.getName());
        }
        for (CardTerminal terminal : terminals) {
            if (READER.equals(terminal.getName())) {
                System.exit(check(terminal, protocol));
            }
        }
        System.err.println("Reader missing: " + READER);
        System.exit(2);
    }

    private static int check(CardTerminal terminal, String protocol) throws CardException {
        System.out.println("Present: " + terminal.isCardPresent());
        Card card;
        try {
            card = terminal.connect(protocol);
        } catch (CardException e) {
            System.err.println("Connect failed: " + e);
            if (e.getCause() != null) {
                System.err.println("Cause: " + e.getCause());
            }
            return 3;
        }
        try {
            System.out.println("ATR: " + HEX.formatHex(card.getATR().getBytes()));
            System.out.println("Protocol: " + card.getProtocol());
            if (send(card, SELECT).getSW() != 0x9000) {
                return 4;
            }
            ResponseAPDU status = send(card, GET_STATUS);
            if (status.getSW() != 0x9000 || status.getNr() != 11) {
                return 5;
            }
            return 0;
        } finally {
            card.disconnect(false);
        }
    }

    private static ResponseAPDU send(Card card, String command) throws CardException {
        var response = card.getBasicChannel().transmit(new CommandAPDU(HEX.parseHex(command)));
        System.out.printf("C: %s  R: %s  SW: %04X%n",
                command, HEX.formatHex(response.getBytes()), response.getSW());
        return response;
    }
}
