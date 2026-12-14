package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.CompteDeProcheIntrouvable;
import ca.vinaitsolution.telesoin.domain.usager.DepotRepresentations;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.GesteDuPersonnel;
import ca.vinaitsolution.telesoin.domain.usager.RepresentantDejaDesigne;
import ca.vinaitsolution.telesoin.domain.usager.Representation;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Désigner le représentant de l'usager (US-646, ADR-0263) : tuteur, mandataire, titulaire de l'autorité parentale ou
 * proche aidant désigné, avec sa qualité, sa pièce justificative si la qualité l'exige, et une échéance de revue.
 *
 * <p>Deux voies, comme pour un proche (US-642) : lier un compte de proche déjà ouvert dans l'établissement — le
 * consentement de portée « représentation » naît alors, et remplace tout consentement plus étroit qu'il tenait —, ou
 * inviter un nouveau représentant, dont le consentement naîtra à l'activation de son compte. Le représentant n'agit
 * jamais sous l'identité de l'usager. Tout se vérifie avant d'écrire.
 */
public class DesignerUnRepresentant {

    private final Sources sources;
    private final SituationsDesUsagers situations;
    private final InviterAuPortail inviter;
    private final Supplier<UUID> identifiants;

    /** Ce que la désignation lit et écrit. */
    public record Sources(DepotUsagers usagers, DepotComptes comptes, DepotConsentements consentements,
                          DepotRepresentations representations, ConsulterLesReferentiels referentiels) {
    }

    /**
     * Le titre saisi : la qualité, la pièce, l'échéance.
     *
     * @param echeance nulle pour l'échéance que l'établissement propose (DYN-05)
     */
    public record CommandeTitre(UUID qualite, String natureDeLaPiece, String referenceDeLaPiece,
                                java.time.LocalDate echeance) {

        TitresDeRepresentation.Saisie saisie() {
            return new TitresDeRepresentation.Saisie(qualite, natureDeLaPiece, referenceDeLaPiece, echeance);
        }
    }

    /** Le compte de proche à lier, par son identifiant de connexion. */
    public record CommandeDesignation(String compte, CommandeTitre titre) {
    }

    /** Le nouveau représentant, par son nom, et sa remise en main propre. */
    public record CommandeInvitation(String nom, CommandeTitre titre, CommandeDeRemise remise) {
    }

    /** La représentation et le consentement nés de la désignation. */
    public record Designation(String representation, String consentement) {
    }

    /** La représentation en attente, et l'invitation remise — le code montré une seule fois. */
    public record InvitationDuRepresentant(String representation, InviterAuPortail.InvitationRemise invitation) {
    }

    public DesignerUnRepresentant(Sources sources, SituationsDesUsagers situations, InviterAuPortail inviter,
                                  Supplier<UUID> identifiants) {
        this.sources = sources;
        this.situations = situations;
        this.inviter = inviter;
        this.identifiants = identifiants;
    }

    @Journalise(ActeJournalise.DESIGNER_UN_REPRESENTANT)
    public Designation designer(ContexteAutorisation contexte, IdentifiantUsager usager,
                                CommandeDesignation commande) {
        AccesAuPortail.exigerLesPermissionsDeLiaison(contexte);
        Usager fiche = AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        CompteUtilisateur compte = compteDeProche(contexte, commande.compte());
        exigerNonDesigne(contexte, usager, compte.identifiantMetier());
        GesteDuPersonnel geste = situations.geste(contexte);
        Representation.Titre titre = new TitresDeRepresentation(sources.referentiels(), situations)
                .titre(contexte, fiche, commande.titre().saisie(), geste);
        Consentement consentement = Consentement.accorder(usager, contexte.etablissement(),
                new Consentement.Beneficiaire(compte.identifiantMetier(), ProchesAidantsDuReferentiel.premierActif(
                        sources.referentiels(), contexte.etablissement()), PorteeConsentement.deRepresentation()),
                geste.le(), geste.par());
        Representation representation = Representation.designer(identifiants.get(), new Representation.Designation(
                new Representation.Ouverture(usager, contexte.etablissement(), compte.nomAffichage()), titre),
                Representation.Lien.parCompte(compte.identifiantMetier(), consentement.identifiant()), geste);
        remplacerLesConsentementsPlusEtroits(contexte, usager, compte.identifiantMetier(), geste);
        sources.consentements().enregistrer(consentement);
        sources.representations().enregistrer(representation);
        return new Designation(representation.identifiant().toString(), consentement.identifiant().toString());
    }

    /**
     * Invite un nouveau représentant : l'invitation part en main propre, et la représentation attend l'activation, qui
     * fera naître le consentement de portée « représentation » et la liera.
     */
    @Journalise(ActeJournalise.INVITER_UN_REPRESENTANT)
    public InvitationDuRepresentant inviter(ContexteAutorisation contexte, IdentifiantUsager usager,
                                            CommandeInvitation commande) {
        AccesAuPortail.exigerLesPermissionsDeLiaison(contexte);
        Usager fiche = AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        GesteDuPersonnel geste = situations.geste(contexte);
        Representation.Titre titre = new TitresDeRepresentation(sources.referentiels(), situations)
                .titre(contexte, fiche, commande.titre().saisie(), geste);
        UUID identifiant = identifiants.get();
        Representation.Designation designation = new Representation.Designation(
                new Representation.Ouverture(usager, contexte.etablissement(), commande.nom()), titre);
        // Le nom et l'échéance se vérifient avant que l'invitation parte : une remise faite ne se reprend pas.
        Representation.designer(identifiant, designation, Representation.Lien.parInvitation(identifiant), geste);
        InviterAuPortail.InvitationRemise remise = inviter.inviterUnRepresentant(contexte, usager, commande.nom(),
                commande.remise());
        Representation representation = Representation.designer(identifiant, designation,
                Representation.Lien.parInvitation(UUID.fromString(remise.invitation().identifiant())), geste);
        sources.representations().enregistrer(representation);
        return new InvitationDuRepresentant(identifiant.toString(), remise);
    }

    /** Un compte actif de proche aidant de l'établissement : jamais un compte du personnel, ni d'ailleurs. */
    private CompteUtilisateur compteDeProche(ContexteAutorisation contexte, String identifiant) {
        return sources.comptes().deLEtablissement(contexte, contexte.etablissement()).stream()
                .filter(compte -> compte.identifiant().equals(identifiant))
                .filter(compte -> compte.estActif() && compte.roles().contains(Role.ROLE_TS_PROCHE))
                .findFirst().orElseThrow(CompteDeProcheIntrouvable::new);
    }

    private void exigerNonDesigne(ContexteAutorisation contexte, IdentifiantUsager usager, String compte) {
        boolean dejaDesigne = sources.representations().deLaFiche(contexte, usager).stream()
                .anyMatch(representation -> representation.estEnVigueur()
                        && representation.lien().compte().filter(compte::equals).isPresent());
        if (dejaDesigne) {
            throw new RepresentantDejaDesigne();
        }
    }

    /**
     * Le consentement de représentation remplace celui, plus étroit, que le proche tenait déjà : versionné par
     * remplacement (ADR-0028), l'ancien est révoqué, et la trace des deux demeure.
     */
    private void remplacerLesConsentementsPlusEtroits(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                     String beneficiaire, GesteDuPersonnel geste) {
        List<Consentement> actifs = sources.consentements().deLUsager(contexte, usager).stream()
                .filter(consentement -> consentement.beneficiaire().equals(beneficiaire)
                        && consentement.estActifA(geste.le()))
                .toList();
        actifs.forEach(consentement -> {
            consentement.revoquer(MOTIF_DE_REMPLACEMENT, geste.le());
            sources.consentements().enregistrer(consentement);
        });
    }

    /** Le motif que retient le consentement remplacé. */
    static final String MOTIF_DE_REMPLACEMENT = "remplacé par un consentement de représentation";
}
