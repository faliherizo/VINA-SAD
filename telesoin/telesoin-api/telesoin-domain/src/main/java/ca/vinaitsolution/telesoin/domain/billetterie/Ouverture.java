package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.UUID;

/** L'identité d'une demande de soutien qui s'ouvre : son identifiant, son numéro de référence et le geste d'ouverture. */
public record Ouverture(UUID billet, NumeroDeReference numero, Geste geste) {

    public Ouverture {
        if (billet == null || numero == null || geste == null) {
            throw new RegleMetierViolee("refus.domaine.billetterie.demande-soutien-ouvre-avec-identifiant-numero",
                    "Une demande de soutien s'ouvre avec son identifiant et son numéro.");
        }
    }
}
