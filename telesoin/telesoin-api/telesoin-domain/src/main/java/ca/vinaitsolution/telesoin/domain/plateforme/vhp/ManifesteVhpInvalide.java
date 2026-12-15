package ca.vinaitsolution.telesoin.domain.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Le manifeste composé ne respecte pas les règles du catalogue VHP : il y serait refusé en entier. */
public class ManifesteVhpInvalide extends RegleMetierViolee {

    public ManifesteVhpInvalide(String ecart) {
        super("refus.domaine.plateforme.manifeste-vhp-invalide", "Manifeste VHP invalide : {{ecart}}.",
                ParametreDeRefus.texte("ecart", ecart));
    }
}
