package ca.vinaitsolution.telesoin.application.soutien;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.journal.PeriodeDuJournal;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.soutien.AccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.ActeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Devis 16.7 (ADR-0037) — ce que le soutien lit sous un accès approuvé.
 *
 * <p>L'autorisation se vérifie <strong>à chaque requête</strong>, par le domaine
 * ({@link AccesDeSoutien#utiliser}) : un accès échu ou révoqué entre deux lectures refuse la seconde. La
 * lecture permise est rattachée à l'accès au registre des actes du soutien, et versée au journal de
 * l'établissement visé ({@link EtablissementVise}), avec sa provenance. Une lecture refusée reste au
 * journal de son auteur seulement.
 */
public class AgirSousAccesDeSoutien {

    private final PortesDuSoutien portes;
    private final GardeDesModules garde;
    private final DepotJournal journal;
    private final PeriodeDuJournal periode;

    public AgirSousAccesDeSoutien(PortesDuSoutien portes, GardeDesModules garde, DepotJournal journal,
                                  PeriodeDuJournal periode) {
        this.portes = portes;
        this.garde = garde;
        this.journal = journal;
        this.periode = periode;
    }

    /** Les paramètres en vigueur d'un module actif de l'établissement. */
    public record VueParametres(String module, Map<String, String> valeurs) {
    }

    /**
     * Une entrée du journal, sans l'usager concerné : le soutien enquête sur ce qui s'est passé (quel
     * acte, quand, accordé ou refusé), non sur qui était soigné.
     */
    public record VueEntree(Instant survenuA, String auteur, List<String> roles, String acte, String libelleActe,
                            boolean reussi, long dureeMillisecondes) {

        static VueEntree de(EntreeJournal entree) {
            return new VueEntree(entree.survenuA(), entree.auteur(),
                    entree.rolesDeLAuteur().stream().map(Role::name).sorted().toList(), entree.acte().name(),
                    entree.acte().libelle(), entree.reussi(), entree.dureeMillisecondes());
        }
    }

    @Journalise(ActeJournalise.LIRE_LA_CONFIGURATION_SOUS_SOUTIEN)
    public List<VueParametres> configuration(ContexteAutorisation contexte, @EtablissementVise String code,
                                             UUID acces) {
        ActeDuSoutien acte = utiliser(contexte, code, acces, PorteeDuSoutien.CONFIGURATION);
        IdentifiantEtablissement etablissement = acte.etablissement();
        Predicate<CleDeModule> offerts = garde.modulesOfferts(ContexteAutorisation.systeme(etablissement));
        List<VueParametres> lus = portes.parametres().modulesParametres().stream()
                .filter(module -> offerts.test(module.cle()))
                .map(module -> new VueParametres(module.cle().valeur(),
                        portes.parametres().enVigueur(etablissement, module.cle().valeur()).valeurs()))
                .toList();
        portes.actes().consigner(acte);
        return lus;
    }

    @Journalise(ActeJournalise.LIRE_LE_JOURNAL_SOUS_SOUTIEN)
    public Page<VueEntree> journal(ContexteAutorisation contexte, @EtablissementVise String code, UUID acces,
                                   Instant depuis, Instant jusqua, Pagination pagination) {
        ActeDuSoutien acte = utiliser(contexte, code, acces, PorteeDuSoutien.JOURNAL);
        ContexteAutorisation chezLEtablissement = ContexteAutorisation.systeme(acte.etablissement());
        PeriodeDuJournal.Bornes bornes = periode.resoudre(chezLEtablissement, depuis, jusqua);
        Page<VueEntree> lues = journal.consulter(chezLEtablissement, bornes.debut(), bornes.fin(), pagination)
                .transformer(VueEntree::de);
        portes.actes().consigner(acte);
        return lues;
    }

    /* L'acte n'est consigné qu'une fois la lecture faite : une lecture en échec n'a rien montré. */
    private ActeDuSoutien utiliser(ContexteAutorisation contexte, String code, UUID identifiant,
                                   PorteeDuSoutien portee) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        AccesDeSoutien acces = portes.accesDe(portes.etablissementInscrit(code), identifiant);
        return acces.utiliser(portes.horodatage().nouvelIdentifiant(), contexte.identifiantUtilisateur(), portee,
                portes.horodatage().maintenant());
    }
}
