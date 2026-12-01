package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.usager.MilieuDeVie;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.RessourcesDesMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.RessourcesDesMilieuxDeVie.RessourceDuMilieuDeVie;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Les milieux de vie d'une requête dits en clair (ADR-0172) : le type par la liste de l'établissement, désactivé
 * compris, et la ressource par le répertoire des partenaires, lue une fois par ressource.
 *
 * <p>Le répertoire n'est lu que par {@link #decrire}, sans lambda : l'essai des lectures journalisées suit chaque appel
 * jusqu'au cas d'utilisation qui journalise, par un seul chemin (LecturesJournaliseesArchitectureTest).
 */
final class MilieuxEnClair {

    private final ValeursDeLaFiche types;
    private final ContexteAutorisation contexte;
    private final RessourcesDesMilieuxDeVie repertoire;
    private final Map<UUID, Optional<RessourceDuMilieuDeVie>> ressources = new HashMap<>();

    /**
     * Un milieu en clair.
     *
     * @param ressource la ressource nommée, si le répertoire la connaît encore
     * @param milieu    « RPA — Résidence des Pins, chambre 12 » : le type, puis la ressource et la précision
     */
    record Description(VueChoix type, Optional<RessourceDuMilieuDeVie> ressource, String milieu) {
    }

    private MilieuxEnClair(ValeursDeLaFiche types, ContexteAutorisation contexte, RessourcesDesMilieuxDeVie repertoire) {
        this.types = types;
        this.contexte = contexte;
        this.repertoire = repertoire;
    }

    static MilieuxEnClair pour(ContexteAutorisation contexte, ConsulterLesReferentiels referentiels,
                               RessourcesDesMilieuxDeVie repertoire) {
        return new MilieuxEnClair(ValeursDeLaFiche.charger(referentiels, contexte.etablissement(),
                List.of(ReferentielsDeLaFiche.MILIEU_DE_VIE)), contexte, repertoire);
    }

    Description decrire(MilieuDeVie milieu) {
        VueChoix type = types.choix(milieu.lieu().type());
        Optional<RessourceDuMilieuDeVie> ressource = Optional.empty();
        Optional<UUID> nommee = milieu.lieu().ressource();
        if (nommee.isPresent()) {
            if (!ressources.containsKey(nommee.get())) {
                ressources.put(nommee.get(), repertoire.ressource(contexte, nommee.get()));
            }
            ressource = ressources.get(nommee.get());
        }
        return new Description(type, ressource, enClair(type, ressource, milieu.lieu().precision()));
    }

    private static String enClair(VueChoix type, Optional<RessourceDuMilieuDeVie> ressource,
                                  Optional<String> precision) {
        StringBuilder enClair = new StringBuilder(type.libelle());
        String separateur = " — ";
        for (Optional<String> partie : List.of(ressource.map(RessourceDuMilieuDeVie::nom), precision)) {
            if (partie.isPresent()) {
                enClair.append(separateur).append(partie.get());
                separateur = ", ";
            }
        }
        return enClair.toString();
    }
}
