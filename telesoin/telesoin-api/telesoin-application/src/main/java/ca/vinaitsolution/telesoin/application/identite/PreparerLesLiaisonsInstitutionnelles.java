package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.AttenteDeLiaison;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsPreparees;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonInstitutionnelle;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonPreparee;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonPrepareeImpossible;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonsPreparees;
import ca.vinaitsolution.telesoin.domain.identite.ObjetEntra;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Critères 18.1, 18.8, 18.12 (ADR-0261) — l'administration de l'établissement prépare, pour un compte existant de
 * <em>son</em> établissement, l'identité fédérée qui l'ouvrira à la première connexion : l'identifiant d'objet Entra ID
 * ({@code oid}) de la personne, ou le sujet attendu.
 *
 * <p>C'est la seconde voie de rattachement qu'ADR-0249 laissait en suite : une personne qui travaille dans deux
 * établissements du même locataire a deux comptes; l'UPN rattache l'un, la liaison préparée l'autre. Elle garde un seul
 * sujet chez son fournisseur et reçoit une affectation dans chacun.
 *
 * <p>Garde-fous : même permission que l'administration des comptes; jamais le compte d'un autre établissement; jamais
 * par-dessus une liaison existante; jamais une identité déjà liée, ou déjà attendue, pour un autre compte; une seule
 * liaison en attente par compte; une échéance fixée par l'établissement. Rien n'est créé ici : ni compte, ni rôle.
 */
public class PreparerLesLiaisonsInstitutionnelles {

    private final Depots depots;
    private final ValiditeDesLiaisonsPreparees validite;
    private final Supplier<UUID> identifiants;
    private final Clock horloge;

    /** Les dépôts consultés, réunis pour garder la signature lisible. */
    public record Depots(DepotLiaisonsPreparees preparees, DepotLiaisonsInstitutionnelles liaisons,
                         DepotComptes comptes, DepotConfigurationsDeFederation configurations) {
    }

    public PreparerLesLiaisonsInstitutionnelles(Depots depots, ValiditeDesLiaisonsPreparees validite,
                                                Supplier<UUID> identifiants, Clock horloge) {
        this.depots = depots;
        this.validite = validite;
        this.identifiants = identifiants;
        this.horloge = horloge;
    }

    /** Ce que l'administration saisit : l'identifiant d'objet Entra ID, le sujet attendu, ou les deux. */
    public record Demande(String objet, String sujet) {
    }

    /** Une liaison en attente, telle que l'écran la montre. */
    public record VueLiaisonPreparee(String compte, String objet, String sujet, String prepareePar,
                                     Instant prepareeLe, Instant expireLe) {
    }

    /**
     * L'état fédéré d'un compte : le fournisseur de l'établissement, la liaison réelle si elle existe, la liaison
     * préparée si elle attend.
     */
    public record VueLiaisonDuCompte(String compte, String emetteur, boolean liee, Instant lieeLe,
                                     VueLiaisonPreparee preparee) {
    }

    /** Les liaisons en attente de l'établissement : l'écran des comptes les signale. */
    public List<VueLiaisonPreparee> enAttente(ContexteAutorisation contexte) {
        exigerAdministration(contexte);
        Instant maintenant = horloge.instant();
        return depots.preparees().ouvertes(contexte.etablissement()).stream()
                .filter(liaison -> liaison.estEnAttenteA(maintenant)).map(PreparerLesLiaisonsInstitutionnelles::vue)
                .toList();
    }

    public VueLiaisonDuCompte consulter(ContexteAutorisation contexte, String compte) {
        exigerAdministration(contexte);
        String identifiant = compteDeLEtablissement(contexte, compte);
        Optional<ConfigurationDeFederation> configuration = depots.configurations().de(contexte.etablissement());
        String emetteur = configuration.map(PreparerLesLiaisonsInstitutionnelles::emetteur).orElse(null);
        Optional<LiaisonInstitutionnelle> liaison = emetteur == null ? Optional.empty()
                : depots.liaisons().duCompte(contexte.etablissement(), emetteur, identifiant);
        VueLiaisonPreparee preparee = enAttenteDuCompte(contexte.etablissement(), identifiant, horloge.instant())
                .map(PreparerLesLiaisonsInstitutionnelles::vue).orElse(null);
        return new VueLiaisonDuCompte(identifiant, emetteur, liaison.isPresent(),
                liaison.map(LiaisonInstitutionnelle::lieeA).orElse(null), preparee);
    }

    @Journalise(ActeJournalise.PREPARER_UNE_LIAISON_INSTITUTIONNELLE)
    public VueLiaisonPreparee preparer(ContexteAutorisation contexte, String compte, Demande demande) {
        exigerAdministration(contexte);
        String identifiant = compteDeLEtablissement(contexte, compte);
        AttenteDeLiaison attente = attente(contexte.etablissement(), demande);
        SignatureDeVersion signature = new SignatureDeVersion(contexte.identifiantUtilisateur(), horloge.instant());
        exigerLibre(contexte.etablissement(), identifiant, attente);
        LiaisonsPreparees ouvertes = new LiaisonsPreparees(depots.preparees().ouvertes(contexte.etablissement()));
        exigerSansConcurrente(ouvertes, identifiant, attente, signature);
        LiaisonPreparee nouvelle = LiaisonPreparee.preparer(identifiants.get(), identifiant, attente,
                new LiaisonPreparee.Preparation(contexte.etablissement(), signature,
                        validite.validiteDesLiaisonsPreparees(contexte.etablissement())));
        depots.preparees().enregistrer(nouvelle);
        return vue(nouvelle);
    }

    @Journalise(ActeJournalise.PREPARER_UNE_LIAISON_INSTITUTIONNELLE)
    public void revoquer(ContexteAutorisation contexte, String compte) {
        exigerAdministration(contexte);
        String identifiant = compteDeLEtablissement(contexte, compte);
        SignatureDeVersion signature = new SignatureDeVersion(contexte.identifiantUtilisateur(), horloge.instant());
        LiaisonPreparee ouverte = enAttenteDuCompte(contexte.etablissement(), identifiant, signature.le())
                .orElseThrow(() -> new RessourceIntrouvable(
                        "refus.application.identite.aucune-liaison-preparee-en-attente",
                        "Aucune liaison Entra ID préparée n'attend pour ce compte."));
        depots.preparees().enregistrer(ouverte.revoquer(signature));
    }

    private Optional<LiaisonPreparee> enAttenteDuCompte(IdentifiantEtablissement etablissement, String compte,
                                                        Instant maintenant) {
        return new LiaisonsPreparees(depots.preparees().ouvertes(etablissement)).duCompte(compte)
                .filter(liaison -> liaison.estEnAttenteA(maintenant));
    }

    /** L'identité attendue, pour le fournisseur que l'établissement a déclaré. */
    private AttenteDeLiaison attente(IdentifiantEtablissement etablissement, Demande demande) {
        ConfigurationDeFederation configuration = depots.configurations().de(etablissement)
                .orElseThrow(() -> new LiaisonPrepareeImpossible(
                        "refus.application.identite.liaison-preparee-sans-fournisseur",
                        "Déclarez d'abord le fournisseur d'identités de l'établissement : une liaison se prépare "
                        + "pour lui."));
        Demande saisie = demande == null ? new Demande(null, null) : demande;
        return new AttenteDeLiaison(emetteur(configuration), configuration.locataire(),
                ObjetEntra.ouAucun(saisie.objet()), saisie.sujet());
    }

    /** Ni par-dessus la liaison du compte, ni avec une identité qui ouvre déjà un autre compte de l'établissement. */
    private void exigerLibre(IdentifiantEtablissement etablissement, String compte, AttenteDeLiaison attente) {
        if (depots.liaisons().duCompte(etablissement, attente.emetteur(), compte).isPresent()) {
            throw new LiaisonPrepareeImpossible("refus.application.identite.compte-deja-lie",
                    "Ce compte est déjà lié à une identité de ce fournisseur : il n'y a rien à préparer.");
        }
        boolean objetLie = attente.objet() != null && depots.liaisons()
                .deLObjet(etablissement, attente.emetteur(), attente.objet().valeur()).isPresent();
        boolean sujetLie = attente.sujetAttendu() != null
                && depots.liaisons().duSujet(etablissement, attente.sujetAttendu()).isPresent();
        if (objetLie || sujetLie) {
            throw new LiaisonPrepareeImpossible("refus.application.identite.identite-deja-liee",
                    "Cette identité Entra ID ouvre déjà un autre compte de l'établissement. Vérifiez l'identifiant "
                    + "d'objet saisi.");
        }
    }

    /**
     * Une seule liaison en attente par compte, et jamais deux comptes qui attendent la même personne. Une liaison
     * échue sans connexion est close au moment où une autre la remplace.
     */
    private void exigerSansConcurrente(LiaisonsPreparees ouvertes, String compte, AttenteDeLiaison attente,
                                       SignatureDeVersion signature) {
        if (ouvertes.attendueAilleurs(attente, compte, signature.le())) {
            throw new LiaisonPrepareeImpossible("refus.application.identite.identite-deja-attendue",
                    "Cette identité Entra ID est déjà attendue pour un autre compte de l'établissement.");
        }
        Optional<LiaisonPreparee> existante = ouvertes.duCompte(compte);
        if (existante.filter(liaison -> liaison.estEnAttenteA(signature.le())).isPresent()) {
            throw new LiaisonPrepareeImpossible("refus.application.identite.liaison-deja-preparee",
                    "Une liaison préparée attend déjà pour ce compte : révoquez-la avant d'en préparer une autre.");
        }
        existante.ifPresent(echue -> depots.preparees().enregistrer(echue.constaterLEcheance(signature)));
    }

    /**
     * Un administrateur ne prépare que pour les comptes de son établissement; un compte d'ailleurs est
     * « introuvable », exactement comme un compte qui n'existe pas (US-648).
     */
    private String compteDeLEtablissement(ContexteAutorisation contexte, String compte) {
        return depots.comptes().parIdentifiantDeConnexion(compte == null ? "" : compte.strip().toLowerCase(Locale.ROOT))
                .filter(trouve -> trouve.etablissement().equals(contexte.etablissement()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.identite.compte-introuvable",
                        "Compte introuvable."))
                .identifiant();
    }

    private static String emetteur(ConfigurationDeFederation configuration) {
        return AttenteDeLiaison.sansBarreFinale(configuration.emetteur().toString());
    }

    private static VueLiaisonPreparee vue(LiaisonPreparee liaison) {
        AttenteDeLiaison attente = liaison.attente();
        return new VueLiaisonPreparee(liaison.compte(), attente.objet() == null ? null : attente.objet().valeur(),
                attente.sujet(), liaison.preparee().par(), liaison.preparee().le(), liaison.expireLe());
    }

    static void exigerAdministration(ContexteAutorisation contexte) {
        contexte.exigerPermission("identite.comptes.gerer", Role.ROLE_TS_ADMINISTRATION);
    }
}
