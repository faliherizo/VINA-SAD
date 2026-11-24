package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import java.time.Instant;

/**
 * La clé du destinataire en vigueur, telle que l'écran la montre : de quoi la reconnaître, sans la clé elle-même —
 * l'organisme l'a déjà, et son empreinte suffit à la comparer.
 */
public record VueCleDuDestinataire(String empreinte, String algorithme, int bits, String enregistreePar,
                                   Instant enregistreeA) implements PrecisionAuJournal {

    static VueCleDuDestinataire de(CleEnregistree enregistree) {
        return new VueCleDuDestinataire(enregistree.cle().empreinte().valeur(), enregistree.cle().algorithme().name(),
                enregistree.cle().bits(), enregistree.enregistreePar(), enregistree.enregistreeA());
    }

    @Override
    public String precisionAuJournal() {
        return "Clé du destinataire %s (%s %d bits)".formatted(empreinte, algorithme, bits);
    }
}
