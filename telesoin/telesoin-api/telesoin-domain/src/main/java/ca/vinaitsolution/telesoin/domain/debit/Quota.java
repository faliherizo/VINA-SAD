package ca.vinaitsolution.telesoin.domain.debit;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;

/**
 * Quota de requêtes d'un client (Devis 19.2, ADR-0049) : au plus {@code limite} requêtes par
 * fenêtre fixe de {@code duree}.
 *
 * <p>Fenêtres fixes, alignées sur l'époque, et non glissantes : toutes les instances de l'API
 * calculent la même fenêtre pour le même instant sans se concerter, et un compteur partagé n'a
 * qu'une ligne à incrémenter par client et par fenêtre. Le prix est connu — un client peut placer
 * jusqu'à deux quotas de part et d'autre d'une frontière de fenêtre — et reste borné.
 *
 * <p>La durée est d'au moins une seconde : en deçà, le quota ne se lirait plus dans l'en-tête de
 * réponse, qui compte en secondes.
 */
public record Quota(int limite, Duration duree) {

    public Quota {
        if (limite < 1 || duree == null || duree.getSeconds() < 1) {
            throw new RegleMetierViolee("refus.domaine.debit.quota-compte-moins-requete-moins-seconde",
                    "Un quota compte au moins une requête sur au moins une seconde.");
        }
    }

    /** Fenêtre qui contient cet instant, identique sur toutes les instances. */
    public FenetreDeQuota fenetreAu(Instant instant) {
        long dureeMs = duree.toMillis();
        long debut = Math.floorDiv(instant.toEpochMilli(), dureeMs) * dureeMs;
        return new FenetreDeQuota(Instant.ofEpochMilli(debut), Instant.ofEpochMilli(debut + dureeMs));
    }

    /**
     * Verdict pour la {@code nombre}-ième requête de la fenêtre, elle-même comprise.
     *
     * <p>La requête refusée est comptée elle aussi : un client qui insiste ne gagne rien à insister,
     * et le compteur n'a jamais à revenir en arrière — opération qu'un compteur partagé ferait mal.
     */
    public Consommation constater(long nombre, FenetreDeQuota fenetre, Instant maintenant) {
        return new Consommation(nombre <= limite, limite, Math.max(0, limite - nombre),
                Duration.between(maintenant, fenetre.fin()));
    }
}
