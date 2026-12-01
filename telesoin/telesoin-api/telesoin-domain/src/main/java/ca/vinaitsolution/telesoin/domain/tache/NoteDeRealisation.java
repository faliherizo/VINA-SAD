package ca.vinaitsolution.telesoin.domain.tache;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Ce qu'a été la réalisation d'une tâche achevée (Devis 5.7, ADR-0052) : le constat, la durée réelle
 * si elle a été notée, et le moment où le travail a été fait.
 *
 * <p>Un motif de transition disait au mieux pourquoi la tâche avait été close; il ne disait ni ce
 * qui avait été constaté, ni combien de temps le geste avait pris, ni quand il avait eu lieu — une
 * tâche fermée le soir pour un appel passé le matin se lisait comme faite le soir. La note répond à
 * ces trois questions, et elle accompagne la ligne d'historique de l'achèvement : elle est conservée
 * en ajout seul avec elle, et son auteur est celui de cette ligne.
 *
 * <p>Le moment de réalisation n'est pas comparé ici à « maintenant » : la note ne lit aucune
 * horloge. C'est la tâche, qui connaît l'instant du passage, qui refuse une réalisation future.
 *
 * @param constat        ce qui a été fait ou constaté; obligatoire, borné
 * @param dureeEnMinutes la durée réelle du travail, en minutes; {@code null} si elle n'a pas été notée
 * @param realiseeA      l'instant où le travail a été fait
 */
public record NoteDeRealisation(String constat, Integer dureeEnMinutes, Instant realiseeA) {

    /** Même borne que la colonne (Liquibase 096) : une erreur de base ne se lit pas. */
    public static final int CONSTAT_MAXIMAL = 2000;
    /** Une journée : au-delà, c'est une erreur de saisie, non une durée de tâche. */
    public static final int DUREE_MAXIMALE_EN_MINUTES = 1440;

    public NoteDeRealisation {
        if (constat == null || constat.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.tache.constat-realisation-obligatoire-dites-ete-fait",
                    "Le constat de réalisation est obligatoire : dites ce qui a été fait.");
        }
        constat = constat.strip();
        if (constat.length() > CONSTAT_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.tache.constat-realisation-tient-caracteres",
                    "Le constat de réalisation tient en {{constatMaximal}} caractères.",
                    ParametreDeRefus.texte("constatMaximal", String.valueOf(CONSTAT_MAXIMAL)));
        }
        if (dureeEnMinutes != null && (dureeEnMinutes < 1 || dureeEnMinutes > DUREE_MAXIMALE_EN_MINUTES)) {
            throw new RegleMetierViolee("refus.domaine.tache.duree-reelle-donne-minutes-1",
                    "La durée réelle se donne en minutes, de 1 à {{dureeMaximaleEnMinutes}}.",
                    ParametreDeRefus.texte("dureeMaximaleEnMinutes", String.valueOf(DUREE_MAXIMALE_EN_MINUTES)));
        }
        Objects.requireNonNull(realiseeA, "realiseeA");
    }

    /** La durée réelle, si elle a été notée. */
    public Optional<Integer> duree() {
        return Optional.ofNullable(dureeEnMinutes);
    }

    /** Vrai si le travail est daté après cet instant — ce qui n'a pas encore eu lieu ne se documente pas. */
    public boolean estPosterieureA(Instant instant) {
        return realiseeA.isAfter(instant);
    }
}
