package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les accès au portail d'un usager, au dossier, pour le personnel (US-642, ADR-0244) : sa dernière invitation, celles
 * de ses proches, les proches aidants liés par un consentement actif, et son compte s'il en a un (US-645). Le
 * personnel milieu de vie n'y figure pas : il n'est pas un proche. Lecture journalisée.
 */
public class ConsulterLePortailDeLUsager {

    private final Sources sources;
    private final Clock horloge;

    /** Ce que la lecture réunit. */
    public record Sources(DepotInvitationsAuPortailDeLUsager invitations, DepotUsagers usagers, DepotConsentements consentements,
                          DepotComptes comptes, ConsulterLesReferentiels referentiels, LireLeCompteDuPortail compte) {
    }

    /** Un proche aidant lié au dossier, et ce que l'usager lui permet. */
    public record VueProcheLie(String consentement, String identifiant, String nom, boolean consultation,
                               boolean saisie, boolean notifications, Instant accordeA) {
    }

    /**
     * @param invitationDeLUsager la plus récente, nulle si l'usager n'a jamais été invité
     * @param compte              le compte de l'usager (US-645), nul s'il n'en a pas
     */
    public record VuePortail(VueInvitation invitationDeLUsager, List<VueInvitation> invitationsDeProches,
                             List<VueProcheLie> prochesLies, LireLeCompteDuPortail.VueCompteDuPortail compte) {
    }

    public ConsulterLePortailDeLUsager(Sources sources, Clock horloge) {
        this.sources = sources;
        this.horloge = horloge;
    }

    @Journalise(ActeJournalise.CONSULTER_LE_PORTAIL_DE_L_USAGER)
    public VuePortail consulter(ContexteAutorisation contexte, IdentifiantUsager usager) {
        AccesAuPortail.exigerLaPermission(contexte);
        AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        Instant maintenant = horloge.instant();
        List<VueInvitation> invitations = sources.invitations().deLaFiche(contexte, usager).stream()
                .map(invitation -> VueInvitation.de(invitation, maintenant)).toList();
        VueInvitation deLUsager = invitations.stream().filter(vue -> vue.nature() == NatureDInvitation.USAGER)
                .findFirst().orElse(null);
        List<VueInvitation> deProches = invitations.stream()
                .filter(vue -> vue.nature() == NatureDInvitation.PROCHE).toList();
        return new VuePortail(deLUsager, deProches, prochesLies(contexte, usager, maintenant),
                sources.compte().vue(contexte, usager).orElse(null));
    }

    private List<VueProcheLie> prochesLies(ContexteAutorisation contexte, IdentifiantUsager usager,
                                           Instant maintenant) {
        Function<IdentifiantValeur, ValeurDeReferentiel> types = sources.referentiels().resolveur(
                contexte.etablissement(), Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE);
        Map<String, CompteUtilisateur> comptes = sources.comptes()
                .deLEtablissement(contexte, contexte.etablissement()).stream()
                .filter(compte -> compte.identifiantMetier() != null)
                .collect(Collectors.toMap(CompteUtilisateur::identifiantMetier, Function.identity(), (un, autre) -> un));
        return sources.consentements().deLUsager(contexte, usager).stream()
                .filter(consentement -> consentement.estActifA(maintenant))
                .filter(consentement -> ProchesAidantsDuReferentiel.estProcheAidant(
                        types.apply(consentement.typeBeneficiaire())))
                .map(consentement -> vue(consentement, Optional.ofNullable(comptes.get(consentement.beneficiaire()))))
                .toList();
    }

    private static VueProcheLie vue(Consentement consentement, Optional<CompteUtilisateur> compte) {
        return new VueProcheLie(consentement.identifiant().toString(),
                compte.map(CompteUtilisateur::identifiant).orElse(consentement.beneficiaire()),
                compte.map(CompteUtilisateur::nomAffichage).orElse(consentement.beneficiaire()),
                consentement.portee().consultationMesures(), consentement.portee().saisieMesures(),
                consentement.portee().receptionNotifications(), consentement.accordeA());
    }
}
