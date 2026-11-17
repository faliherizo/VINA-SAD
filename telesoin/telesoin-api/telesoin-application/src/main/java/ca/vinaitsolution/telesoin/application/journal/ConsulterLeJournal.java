package ca.vinaitsolution.telesoin.application.journal;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * FONC-S02 (Contrat 10.12) — le journal détaillé, consultable par l'établissement lui-même.
 *
 * <p>Le contrat exige que la date et l'auteur de chaque opération soient <em>démontrables</em> et
 * que l'organisme y ait accès. Les chiffres agrégés de {@link ConsulterUtilisation} ne démontrent
 * rien sur un acte précis : il faut la ligne — qui, quand, quel acte, sur quel dossier, accordé ou
 * refusé. Le dossier n'est désigné que par son identifiant : le journal sert à reconstituer un
 * accès, non à lire un nom.
 *
 * <p>La consultation est elle-même journalisée : qui lit le journal y laisse sa trace.
 */
public class ConsulterLeJournal {

    /** Au-delà, la consultation devient une extraction, qui a son propre chemin. */
    static final Duration PERIODE_MAXIMALE = Duration.ofDays(400);

    private final DepotJournal depot;
    private final ParametresDEtablissement parametres;
    private final Clock horloge;

    public ConsulterLeJournal(DepotJournal depot, ParametresDEtablissement parametres, Clock horloge) {
        this.depot = depot;
        this.parametres = parametres;
        this.horloge = horloge;
    }

    public record VueEntree(Instant survenuA, String auteur, List<String> roles, String acte,
                            String libelleActe, String usager, boolean reussi,
                            long dureeMillisecondes) {
    }

    @Journalise(ActeJournalise.CONSULTER_LE_JOURNAL)
    public Page<VueEntree> executer(ContexteAutorisation contexte, Instant depuis, Instant jusqua,
                                    Pagination pagination) {
        contexte.exigerPermission("plateforme.journal.consulter", Role.ROLE_TS_ADMINISTRATION,
                Role.ROLE_TS_PILOTAGE);
        Instant fin = jusqua == null ? horloge.instant() : jusqua;
        // DYN-05 : la période proposée par défaut est un paramètre de l'établissement.
        Instant debut = depuis == null
                ? fin.minus(Duration.ofDays(parametres.enVigueur(contexte.etablissement(), "plateforme")
                        .entier("journalPeriodeParDefautJours")))
                : depuis;
        if (!debut.isBefore(fin)) {
            throw new RegleMetierViolee("Le début de la période précède sa fin.");
        }
        if (Duration.between(debut, fin).compareTo(PERIODE_MAXIMALE) > 0) {
            throw new RegleMetierViolee(("Une consultation couvre au plus %d jours; au-delà, "
                    + "utilisez l'extraction.").formatted(PERIODE_MAXIMALE.toDays()));
        }
        return depot.consulter(contexte, debut, fin, pagination).transformer(ConsulterLeJournal::versVue);
    }

    private static VueEntree versVue(EntreeJournal entree) {
        return new VueEntree(entree.survenuA(), entree.auteur(),
                entree.rolesDeLAuteur().stream().map(Role::name).sorted().toList(),
                entree.acte().name(), entree.acte().libelle(),
                entree.usagerEventuel().map(IdentifiantUsager::toString).orElse(null),
                entree.reussi(), entree.dureeMillisecondes());
    }
}
