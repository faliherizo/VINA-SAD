package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueEquipe;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.demande.CommentaireDOrientation;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.DepotOrientations;
import ca.vinaitsolution.telesoin.domain.demande.Destinataire;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.PartenairesDestinataires;
import ca.vinaitsolution.telesoin.domain.demande.PartenairesDestinataires.PartenaireDestinataire;
import ca.vinaitsolution.telesoin.domain.demande.StatutDOrientation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Orientation d'une demande vers une autre équipe de l'établissement, et son suivi : acceptation,
 * refus, retrait, commentaires et statut (critère 2.4 du Devis, côté interne, ADR-0029).
 *
 * <p>L'équipe qui porte la demande l'oriente; l'équipe destinataire accepte ou refuse, avec motif pour
 * un refus; l'émettrice peut la retirer tant qu'aucune réponse n'est venue. Les deux équipes lisent et
 * commentent l'orientation. L'acceptation confie la demande au destinataire, ce que l'historique de la
 * demande consigne.
 *
 * <p>Une demande s'oriente aussi vers un partenaire autorisé du répertoire (lot I, ADR-0047) : actif, d'un type
 * qui ouvre le portail, sous une entente en vigueur qui couvre le service demandé, et si l'usager admet le
 * partage avec les partenaires. Le partenaire seul accepte ou refuse, depuis son portail; l'émettrice peut
 * retirer l'orientation tant qu'il n'a pas répondu, et garde la demande.
 */
public class OrienterLesDemandes {

    private final AccesAuxDemandes acces;
    private final DepotOrientations orientations;
    private final PartenairesDestinataires partenaires;
    private final ConsentementsParFinalite consentements;

    public OrienterLesDemandes(SourcesDesDemandes sources, DepotOrientations orientations,
                               PartenairesDestinataires partenaires, ConsentementsParFinalite consentements) {
        this.acces = new AccesAuxDemandes(sources);
        this.orientations = orientations;
        this.partenaires = partenaires;
        this.consentements = consentements;
    }

    public record VueCommentaire(String auteur, Instant ecritA, String texte) {
    }

    /** Le partenaire destinataire d'une orientation, nommé. */
    public record VuePartenaire(String identifiant, String nom) {
    }

    /**
     * Une orientation et son suivi.
     *
     * @param destinataire l'équipe destinataire; {@code null} pour un partenaire
     * @param partenaire   le partenaire destinataire; {@code null} pour une équipe
     */
    public record VueOrientation(String identifiant, String demande, String nomUsager, VueEquipe emettrice,
                                 String typeDeDestinataire, VueEquipe destinataire, VuePartenaire partenaire,
                                 String motif, String statut,
                                 String libelleStatut, String proposeePar, Instant proposeeA, String reponduePar,
                                 Instant reponduA, String motifDeReponse, boolean peutRepondre, boolean peutRetirer,
                                 List<VueCommentaire> commentaires) {
    }

    @Journalise(ActeJournalise.ORIENTER_UNE_DEMANDE)
    public VueOrientation orienter(ContexteAutorisation contexte, String demande, UUID equipe, String motif) {
        AccesAuxDemandes.exigerLOrientation(contexte);
        DemandeDeService orientee = acces.demande(contexte, demande, AccesAuxDemandes.ORIENTER);
        Equipe destinataire = acces.equipeActive(contexte, equipe);
        return proposer(contexte, orientee, new Destinataire.Equipe(destinataire.identifiant()), motif);
    }

    /**
     * Oriente la demande vers un partenaire autorisé du répertoire (critère 2.4, ADR-0047) : actif, d'un type qui
     * ouvre le portail, sous une entente en vigueur qui couvre le service demandé — et seulement si l'usager
     * admet le partage avec les partenaires.
     */
    @Journalise(ActeJournalise.ORIENTER_UNE_DEMANDE)
    public VueOrientation orienterVersUnPartenaire(ContexteAutorisation contexte, String demande, UUID partenaire,
                                                   String motif) {
        AccesAuxDemandes.exigerLOrientation(contexte);
        DemandeDeService orientee = acces.demande(contexte, demande, AccesAuxDemandes.ORIENTER);
        if (partenaire == null) {
            throw new RegleMetierViolee("refus.application.demande.choisissez-partenaire-vers-orienter-demande",
                    "Choisissez le partenaire vers qui orienter la demande.");
        }
        PartenaireDestinataire destinataire = partenaires.partenaire(contexte, partenaire)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.demande.partenaire-introuvable",
                        "Partenaire introuvable : {{partenaire}}",
                        ParametreDeRefus.texte("partenaire", String.valueOf(partenaire))));
        destinataire.exigerPour(orientee.rattachements().service());
        consentements.exiger(contexte.etablissement(), orientee.usager(), TraitementSoumisAuConsentement.PARTENAIRES);
        return proposer(contexte, orientee, new Destinataire.Partenaire(destinataire.identifiant()), motif);
    }

    private VueOrientation proposer(ContexteAutorisation contexte, DemandeDeService orientee, Destinataire destinataire,
                                    String motif) {
        if (orientations.deLaDemande(contexte, orientee.identifiant()).stream()
                .anyMatch(OrientationDeDemande::estEnAttenteDeReponse)) {
            throw new RegleMetierViolee("refus.application.demande.orientation-demande-attend-deja-sa-reponse",
                    "Une orientation de cette demande attend déjà sa réponse.");
        }
        OrientationDeDemande orientation = OrientationDeDemande.proposer(acces.sources().identifiants().get(), orientee,
                destinataire, motif,
                new OrientationDeDemande.Proposition(contexte.identifiantUtilisateur(), acces.maintenant(contexte)));
        orientations.proposer(orientation);
        return vues(contexte, List.of(orientation)).getFirst();
    }

    /**
     * Accepte ou refuse l'orientation, au nom de l'équipe destinataire; ou la retire, au nom de
     * l'émettrice. Une seule réponse : une orientation déjà répondue ne se répond plus. Un partenaire répond
     * depuis son portail, jamais l'établissement à sa place.
     *
     * @param statut {@code ACCEPTEE}, {@code REFUSEE} ou {@code RETIREE}
     */
    @Journalise(ActeJournalise.REPONDRE_A_UNE_ORIENTATION)
    public VueOrientation repondre(ContexteAutorisation contexte, String orientation, String statut, String motif) {
        AccesAuxDemandes.exigerLOrientation(contexte);
        OrientationDeDemande lue = charger(contexte, orientation);
        StatutDOrientation decision = decision(statut);
        IdentifiantEquipe repondante = decision == StatutDOrientation.RETIREE ? lue.emettrice()
                : equipeDestinataire(lue).orElseThrow(() -> new AccesRefuse("refus.application.demande.seul-partenaire-accepte-refuse-orientation-lui",
                        "Seul le partenaire accepte ou refuse une "
                        + "orientation qui lui est adressée, depuis son portail; votre équipe peut la retirer."));
        acces.exigerLaPortee(contexte, AccesAuxDemandes.ORIENTER, repondante);
        OrientationDeDemande repondue = lue.repondre(new OrientationDeDemande.Reponse(decision,
                contexte.identifiantUtilisateur(), acces.maintenant(contexte), motif));
        // Tout est vérifié avant la première écriture : la demande confiée au destinataire d'abord, en
        // mémoire, puis la réponse inscrite sous condition, puis la demande — aucun geste à moitié fait.
        Optional<DemandeDeService> confiee = Optional.empty();
        if (decision == StatutDOrientation.ACCEPTEE) {
            DemandeDeService demande = acces.sources().demandes().demande(contexte, lue.demande())
                    .orElseThrow(() -> new RessourceIntrouvable("refus.application.demande.demande-introuvable-2",
                            "Demande introuvable : {{lue}}",
                            ParametreDeRefus.texte("lue", String.valueOf(lue.demande()))));
            demande.confierA(repondante, lue.motif(), acces.acte(contexte));
            confiee = Optional.of(demande);
        }
        if (!orientations.repondre(repondue)) {
            throw new RegleMetierViolee("refus.application.demande.orientation-vient-recevoir-autre-reponse",
                    "Cette orientation vient de recevoir une autre réponse : rechargez.");
        }
        confiee.ifPresent(acces.sources().demandes()::enregistrer);
        return vues(contexte, List.of(repondue)).getFirst();
    }

    @Journalise(ActeJournalise.COMMENTER_UNE_ORIENTATION)
    public VueOrientation commenter(ContexteAutorisation contexte, String orientation, String texte) {
        AccesAuxDemandes.exigerLOrientation(contexte);
        OrientationDeDemande lue = charger(contexte, orientation);
        orientations.commenter(new CommentaireDOrientation(acces.sources().identifiants().get(), lue.identifiant(),
                contexte.identifiantUtilisateur(), acces.maintenant(contexte), texte));
        return vues(contexte, List.of(lue)).getFirst();
    }

    /** Les orientations d'une demande, avec leurs commentaires, les plus récentes d'abord. */
    @Journalise(ActeJournalise.CONSULTER_UNE_DEMANDE)
    public List<VueOrientation> deLaDemande(ContexteAutorisation contexte, String demande) {
        AccesAuxDemandes.exigerLaConsultation(contexte);
        DemandeDeService lue = acces.demande(contexte, demande, AccesAuxDemandes.CONSULTER);
        return vues(contexte, orientations.deLaDemande(contexte, lue.identifiant()));
    }

    /** Les orientations qui attendent une réponse des équipes de la personne — ou de tout l'établissement. */
    @Journalise(ActeJournalise.CONSULTER_LA_FILE_DES_DEMANDES)
    public List<VueOrientation> aRepondre(ContexteAutorisation contexte) {
        AccesAuxDemandes.exigerLOrientation(contexte);
        return vues(contexte, orientations.enAttente(contexte, acces.porteeDe(contexte, AccesAuxDemandes.ORIENTER)));
    }

    private OrientationDeDemande charger(ContexteAutorisation contexte, String identifiant) {
        OrientationDeDemande lue = orientations.orientation(contexte, AccesAuxDemandes.cle(identifiant))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.demande.orientation-introuvable",
                        "Orientation introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        if (!acces.couvre(contexte, AccesAuxDemandes.ORIENTER, lue.emettrice()) && equipeDestinataire(lue)
                .filter(equipe -> acces.couvre(contexte, AccesAuxDemandes.ORIENTER, equipe)).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.demande.orientation-introuvable",
                    "Orientation introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
        return lue;
    }

    private static Optional<IdentifiantEquipe> equipeDestinataire(OrientationDeDemande orientation) {
        return switch (orientation.destinataire()) {
            case Destinataire.Equipe equipe -> Optional.of(equipe.equipe());
            case Destinataire.Partenaire partenaire -> Optional.empty();
        };
    }

    private VuePartenaire partenaire(ContexteAutorisation contexte, OrientationDeDemande orientation) {
        return switch (orientation.destinataire()) {
            case Destinataire.Equipe equipe -> null;
            case Destinataire.Partenaire partenaire -> new VuePartenaire(partenaire.partenaire().toString(),
                    partenaires.partenaire(contexte, partenaire.partenaire()).map(PartenaireDestinataire::nom)
                            .orElse("Partenaire retiré du répertoire"));
        };
    }

    private static StatutDOrientation decision(String statut) {
        for (StatutDOrientation possible : List.of(StatutDOrientation.ACCEPTEE, StatutDOrientation.REFUSEE,
                StatutDOrientation.RETIREE)) {
            if (possible.name().equals(statut)) {
                return possible;
            }
        }
        throw new RegleMetierViolee("refus.application.demande.reponse-inconnue-attendue-acceptee-refusee-retiree",
                "Réponse inconnue : « {{statut}} »; attendue : ACCEPTEE, REFUSEE ou RETIREE.",
                ParametreDeRefus.texte("statut", String.valueOf(statut)));
    }

    private List<VueOrientation> vues(ContexteAutorisation contexte, List<OrientationDeDemande> lues) {
        RedactionDesVues redaction = new RedactionDesVues(acces, contexte);
        redaction.nommer(lues.stream().map(OrientationDeDemande::usager).toList());
        Map<UUID, List<VueCommentaire>> commentaires = orientations.commentaires(contexte,
                        lues.stream().map(OrientationDeDemande::identifiant).toList()).stream()
                .collect(Collectors.groupingBy(CommentaireDOrientation::orientation, Collectors.mapping(
                        c -> new VueCommentaire(c.auteur(), c.ecritA(), c.texte()), Collectors.toList())));
        return lues.stream().map(o -> vue(contexte, redaction, o, commentaires.getOrDefault(o.identifiant(), List.of())))
                .toList();
    }

    private VueOrientation vue(ContexteAutorisation contexte, RedactionDesVues redaction, OrientationDeDemande o,
                               List<VueCommentaire> commentaires) {
        var reponse = o.reponseDonnee();
        boolean enAttente = o.estEnAttenteDeReponse();
        return new VueOrientation(o.identifiant().toString(), o.demande().toString(), redaction.nomDe(o.usager()),
                redaction.equipe(o.emettrice()), o.destinataire().type(),
                equipeDestinataire(o).map(redaction::equipe).orElse(null), partenaire(contexte, o), o.motif(),
                o.statut().name(), o.statut().libelle(), o.proposition().par(), o.proposition().le(),
                reponse.map(OrientationDeDemande.Reponse::par).orElse(null),
                reponse.map(OrientationDeDemande.Reponse::le).orElse(null),
                reponse.map(OrientationDeDemande.Reponse::motif).orElse(null),
                enAttente && equipeDestinataire(o)
                        .filter(equipe -> acces.couvre(contexte, AccesAuxDemandes.ORIENTER, equipe)).isPresent(),
                enAttente && acces.couvre(contexte, AccesAuxDemandes.ORIENTER, o.emettrice()), commentaires);
    }
}
