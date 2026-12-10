package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * La clôture définitive est demandée alors que le paquet de fin de contrat n'a pas été remis.
 *
 * <p>Typée : c'est la règle qui protège l'obligation du Contrat 10.06, et un appelant doit pouvoir
 * la reconnaître sans lire son message.
 */
public class RemiseDeFinDeContratManquante extends RegleMetierViolee {

    public RemiseDeFinDeContratManquante() {
        super("refus.domaine.donnees.remise-de-fin-de-contrat-manquante",
                "La clôture définitive attend la remise du paquet de fin de contrat à l'organisme "
                + "(Contrat 10.06) : produisez-le, remettez-le, puis consignez la remise.");
    }
}
