package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;

/**
 * Ce qui a été rendu (critère 7.1, ADR-0043) : le début et la fin, la durée effective — au plus l'écart
 * entre les deux, car une pause s'en retranche —, le lieu et les tâches réalisées.
 *
 * <p>Addenda 3, Q19 (ADR-0233) : le mode de réalisation — en présence à domicile, par téléphone, en
 * visioconférence… (référentiel {@link ReferentielsDesServicesRendus#MODE_DE_REALISATION}) — pour que les
 * statistiques transmises à I-CLSC disent comment l'intervention a réellement eu lieu. Absent, il est « non
 * précisé » : c'est le cas de tout service rendu avant l'addenda, et d'une saisie qui ne le dit pas.
 *
 * @param mode le mode de réalisation, s'il a été dit
 */
public record Realisation(Intervalle periode, Duration duree, String lieu, Set<IdentifiantValeur> taches,
                          Optional<IdentifiantValeur> mode) {

    static final int LIEU_MAXIMAL = 300;

    public Realisation {
        if (periode == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.service-rendu-dit-quand-commence-quand-fini",
                    "Un service rendu dit quand il a commencé et quand il a fini.");
        }
        if (duree == null || duree.toMinutes() < 1 || duree.compareTo(periode.duree()) > 0) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.duree-service-compte-moins-minute-plus-temps",
                    "La durée du service compte au moins une minute, et au plus le temps entre "
                    + "son début et sa fin.");
        }
        if (lieu == null || lieu.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.service-rendu-dit-ete",
                    "Un service rendu dit où il l'a été.");
        }
        lieu = lieu.strip();
        if (lieu.length() > LIEU_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.lieu-tient-caracteres",
                    "Le lieu tient en {{lieuMaximal}} caractères.",
                    ParametreDeRefus.texte("lieuMaximal", String.valueOf(LIEU_MAXIMAL)));
        }
        taches = taches == null ? Set.of() : Set.copyOf(taches);
        mode = mode == null ? Optional.empty() : mode;
    }

    /** Une réalisation dont le mode n'est pas précisé. */
    public Realisation(Intervalle periode, Duration duree, String lieu, Set<IdentifiantValeur> taches) {
        this(periode, duree, lieu, taches, Optional.empty());
    }
}
