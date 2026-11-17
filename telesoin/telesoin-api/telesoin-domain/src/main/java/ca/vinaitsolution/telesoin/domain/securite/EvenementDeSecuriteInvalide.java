package ca.vinaitsolution.telesoin.domain.securite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Une inscription au registre des événements de sécurité est incomplète ou incohérente (Contrat 10.23.05). */
public class EvenementDeSecuriteInvalide extends RegleMetierViolee {
    public EvenementDeSecuriteInvalide(String message) {
        super(message);
    }
}
