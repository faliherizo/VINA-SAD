package ca.vinaitsolution.telesoin.application.consentement;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.EtatDuConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.HistoriqueDuConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.PolitiqueDesFinalites;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Consentements de l'usager par finalité (critère 16.18 du Devis, ADR-0028) : consigner un accord, un
 * refus ou une révocation avec sa preuve, et relire l'historique.
 *
 * <p>La preuve n'est pas saisie, sauf ce que seule la personne présente peut dire : l'instant vient de
 * l'horloge, la personne qui recueille vient de la session; le moyen de recueil et la version du texte
 * présenté sont choisis ou indiqués par elle. Rien ne se modifie ni ne se retire : une révocation
 * s'ajoute après l'accord qu'elle retire.
 *
 * <p>Les permissions sont celles des consentements donnés à des tiers ({@code usager.consentements.*}) :
 * ce sont les mêmes personnes — l'équipe et l'inscription — qui recueillent l'un et l'autre.
 */
public class GererLesConsentementsParFinalite {

    private static final String GERER = "usager.consentements.gerer";
    private static final String CONSULTER = "usager.consentements.consulter";

    /** Code du moyen de recueil « depuis l'espace de l'usager » (référentiel du moyen, Liquibase 154). */
    public static final String MOYEN_DE_L_ESPACE = "ESPACE_DE_L_USAGER";

    /** Version du texte que l'espace de l'usager présente avant l'accord ou le refus (clé de libellé, version). */
    static final String TEXTE_DE_L_ESPACE = "ecran.mes-consentements.explication v1";

    private final DepotDeclarationsDeConsentement depot;
    private final DepotUsagers depotUsagers;
    private final ConsulterLesReferentiels referentiels;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public GererLesConsentementsParFinalite(DepotDeclarationsDeConsentement depot, DepotUsagers depotUsagers,
                                            ConsulterLesReferentiels referentiels, Clock horloge,
                                            Supplier<UUID> identifiants) {
        this.depot = depot;
        this.depotUsagers = depotUsagers;
        this.referentiels = referentiels;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /**
     * Une déclaration à consigner. {@code finalite} et {@code moyen} sont des identifiants de valeurs
     * des référentiels « finalite-de-consentement » et « moyen-de-recueil-du-consentement ».
     */
    public record Declaration(UUID finalite, Nature nature, UUID moyen, String versionDuTexte, String motif) {
    }

    public record VueDeclaration(String identifiant, int rang, String nature, Instant survenueA, String recueilliPar,
                                 String moyen, String versionDuTexte, String motif) {
    }

    /**
     * Une finalité et la position de l'usager. {@code traitement} est le code du traitement gouverné,
     * {@code null} si la finalité n'en gouverne aucun; {@code admis} dit si ce traitement agit aujourd'hui.
     */
    public record VueFinalite(String identifiant, String libelle, boolean active, String traitement,
                              String traitementEnClair, boolean consentementExige, String etat, boolean admis,
                              List<VueDeclaration> historique) {
    }

    @Journalise(ActeJournalise.DECLARER_CONSENTEMENT_A_UNE_FINALITE)
    public UUID declarer(ContexteAutorisation contexte, IdentifiantUsager usager, Declaration declaration) {
        contexte.exigerPermission(GERER, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT);
        if (declaration == null || declaration.nature() == null) {
            throw new RegleMetierViolee("refus.application.consentement.indiquez-agit-accord-refus-revocation",
                    "Indiquez s'il s'agit d'un accord, d'un refus ou d'une révocation.");
        }
        return consigner(contexte, usager, declaration);
    }

    private UUID consigner(ContexteAutorisation contexte, IdentifiantUsager usager, Declaration declaration) {
        exigerLUsager(contexte, usager);

        IdentifiantValeur finalite = finaliteVisee(contexte, declaration);
        ValeurDeReferentiel moyen = referentiels.exigerActive(contexte.etablissement(),
                FinaliteDeConsentement.REFERENTIEL_DU_MOYEN, declaration.moyen());
        List<DeclarationDeConsentement> precedentes = depot.deLUsager(contexte.etablissement(), usager).stream()
                .filter(precedente -> precedente.finalite().equals(finalite)).toList();

        DeclarationDeConsentement nouvelle = new HistoriqueDuConsentement(contexte.etablissement(), usager, finalite,
                precedentes).declarer(identifiants.get(), declaration.nature(), new DeclarationDeConsentement.Preuve(
                        horloge.instant(), contexte.identifiantUtilisateur(), moyen.id(), declaration.versionDuTexte(),
                        declaration.motif()));
        depot.ajouter(nouvelle);
        return nouvelle.identifiant();
    }

    /**
     * Devis 16.18 (US-472) — l'usager consigne lui-même sa déclaration, depuis son espace : accord, refus ou révocation.
     * Le moyen est celui de l'établissement pour ce canal ({@link #MOYEN_DE_L_ESPACE}), la version du texte celle que
     * l'espace présente; l'usager ne choisit ni l'un ni l'autre, et ne déclare que pour lui-même.
     */
    @Journalise(ActeJournalise.DECLARER_CONSENTEMENT_A_UNE_FINALITE)
    public UUID declarerPourSoi(ContexteAutorisation contexte, IdentifiantUsager usager, UUID finalite, Nature nature,
                                String motif) {
        exigerLUsagerLuiMeme(contexte, usager);
        if (nature == null) {
            throw new RegleMetierViolee("refus.application.consentement.indiquez-agit-accord-refus-revocation",
                    "Indiquez s'il s'agit d'un accord, d'un refus ou d'une révocation.");
        }
        UUID moyen = referentiels.referentiel(contexte.etablissement(), FinaliteDeConsentement.REFERENTIEL_DU_MOYEN)
                .valeurs().stream().filter(valeur -> MOYEN_DE_L_ESPACE.equals(valeur.code()) && valeur.active())
                .findFirst().map(valeur -> valeur.id().valeur())
                .orElseThrow(() -> new RegleMetierViolee("refus.application.consentement.votre-etablissement-recueille-encore",
                        "Votre établissement ne recueille pas encore les consentements "
                        + "depuis votre espace : adressez-vous à votre équipe de soins."));
        return consigner(contexte, usager, new Declaration(finalite, nature, moyen,
                nature == Nature.REVOCATION ? null : TEXTE_DE_L_ESPACE, motif));
    }

    /** Ses propres consentements, lus par l'usager depuis son espace. */
    @Journalise(ActeJournalise.CONSULTER_LES_CONSENTEMENTS)
    public List<VueFinalite> consulterPourSoi(ContexteAutorisation contexte, IdentifiantUsager usager) {
        exigerLUsagerLuiMeme(contexte, usager);
        return vues(contexte, usager);
    }

    private static void exigerLUsagerLuiMeme(ContexteAutorisation contexte, IdentifiantUsager usager) {
        if (!contexte.possede(Role.ROLE_TS_USAGER) || !contexte.identifiantUtilisateur().equals(usager.toString())) {
            throw new AccesRefuse("refus.application.consentement.seul-usager-lui-meme-prononce-depuis-son-espace",
                    "Seul l'usager lui-même se prononce depuis son espace sur ses consentements.");
        }
    }

    /** Les finalités actives, et celles qui, désactivées depuis, gardent un historique pour cet usager. */
    @Journalise(ActeJournalise.CONSULTER_LES_CONSENTEMENTS)
    public List<VueFinalite> consulter(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION);
        exigerLUsager(contexte, usager);
        return vues(contexte, usager);
    }

    private List<VueFinalite> vues(ContexteAutorisation contexte, IdentifiantUsager usager) {
        Referentiel finalites = referentiels.referentiel(contexte.etablissement(), FinaliteDeConsentement.REFERENTIEL);
        Function<IdentifiantValeur, ValeurDeReferentiel> moyens = referentiels.resolveur(contexte.etablissement(),
                FinaliteDeConsentement.REFERENTIEL_DU_MOYEN);
        List<DeclarationDeConsentement> declarations = depot.deLUsager(contexte.etablissement(), usager);

        return finalites.valeurs().stream()
                .map(FinaliteDeConsentement::depuis)
                .map(finalite -> versVue(finalite, declarations.stream()
                        .filter(declaration -> declaration.finalite().equals(finalite.id())).toList(), moyens))
                .filter(vue -> vue.active() || !vue.historique().isEmpty())
                .toList();
    }

    /**
     * Accord et refus visent une finalité active : on ne recueille plus sur ce que l'établissement a
     * retiré. Une révocation, elle, reste toujours possible — retirer son consentement ne dépend pas
     * de l'état de la liste.
     */
    private IdentifiantValeur finaliteVisee(ContexteAutorisation contexte, Declaration declaration) {
        if (declaration.nature() != Nature.REVOCATION) {
            return referentiels.exigerActive(contexte.etablissement(), FinaliteDeConsentement.REFERENTIEL,
                    declaration.finalite()).id();
        }
        if (declaration.finalite() == null) {
            throw new RegleMetierViolee("refus.application.consentement.indiquez-finalite-dont-consentement-revoque",
                    "Indiquez la finalité dont le consentement est révoqué.");
        }
        return referentiels.referentiel(contexte.etablissement(), FinaliteDeConsentement.REFERENTIEL)
                .valeur(new IdentifiantValeur(declaration.finalite())).id();
    }

    private void exigerLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        depotUsagers.parIdentifiant(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.consentement.aucune-fiche-usager",
                        "Aucune fiche pour cet usager."));
    }

    private static VueFinalite versVue(FinaliteDeConsentement finalite, List<DeclarationDeConsentement> declarations,
                                       Function<IdentifiantValeur, ValeurDeReferentiel> moyens) {
        EtatDuConsentement etat = PolitiqueDesFinalites.etat(finalite.id(), declarations);
        List<VueDeclaration> historique = declarations.stream()
                .sorted(Comparator.comparingInt(DeclarationDeConsentement::rang).reversed())
                .map(declaration -> new VueDeclaration(declaration.identifiant().toString(), declaration.rang(),
                        declaration.nature().name(), declaration.preuve().survenueA(),
                        declaration.preuve().recueilliPar(),
                        moyens.apply(declaration.preuve().moyen()).libelles().francais(),
                        declaration.preuve().versionDuTexte(), declaration.preuve().motif()))
                .toList();
        return new VueFinalite(finalite.id().valeur().toString(), finalite.libelle(), finalite.estActive(),
                finalite.traitement().map(Enum::name).orElse(null),
                finalite.traitement().map(TraitementSoumisAuConsentement::enClair).orElse(null),
                finalite.consentementExige(), etat.name(), finalite.admet(etat), historique);
    }
}
