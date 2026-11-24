package ca.vinaitsolution.telesoin.application.journal;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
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

    private final DepotJournal depot;
    private final PeriodeDuJournal periode;

    public ConsulterLeJournal(DepotJournal depot, ParametresDEtablissement parametres, Clock horloge) {
        this.depot = depot;
        this.periode = new PeriodeDuJournal(parametres, horloge);
    }

    /**
     * @param parLaPlateforme acte posé par l'exploitation de la plateforme sur cet établissement
     *                        (DYN-SA-09) — l'établissement d'origine n'est pas exposé, seulement le fait
     * @param precision       ce que l'acte a produit, s'il le précise (ADR-0083); nulle sinon
     */
    public record VueEntree(Instant survenuA, String auteur, List<String> roles, String acte,
                            String libelleActe, String usager, boolean reussi,
                            long dureeMillisecondes, boolean parLaPlateforme, String precision) {
    }

    @Journalise(ActeJournalise.CONSULTER_LE_JOURNAL)
    public Page<VueEntree> executer(ContexteAutorisation contexte, Instant depuis, Instant jusqua,
                                    Pagination pagination) {
        contexte.exigerPermission("plateforme.journal.consulter", Role.ROLE_TS_ADMINISTRATION,
                Role.ROLE_TS_PILOTAGE);
        PeriodeDuJournal.Bornes bornes = periode.resoudre(contexte, depuis, jusqua);
        return depot.consulter(contexte, bornes.debut(), bornes.fin(), pagination)
                .transformer(ConsulterLeJournal::versVue);
    }

    static VueEntree versVue(EntreeJournal entree) {
        return new VueEntree(entree.survenuA(), entree.auteur(),
                entree.rolesDeLAuteur().stream().map(Role::name).sorted().toList(),
                entree.acte().name(), entree.acte().libelle(),
                entree.usagerEventuel().map(IdentifiantUsager::toString).orElse(null),
                entree.reussi(), entree.dureeMillisecondes(), entree.provenanceEventuelle().isPresent(),
                entree.precisionEventuelle().orElse(null));
    }
}
