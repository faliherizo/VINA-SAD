package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueEquipe;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.demande.CommentaireDOrientation;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.DepotOrientations;
import ca.vinaitsolution.telesoin.domain.demande.Destinataire;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.StatutDOrientation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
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
 * demande consigne. Le partenaire externe viendra comme une autre forme de destinataire (lot des
 * partenaires), sans changer ce suivi.
 */
public class OrienterLesDemandes {

    private final AccesAuxDemandes acces;
    private final DepotOrientations orientations;

    public OrienterLesDemandes(SourcesDesDemandes sources, DepotOrientations orientations) {
        this.acces = new AccesAuxDemandes(sources);
        this.orientations = orientations;
    }

    public record VueCommentaire(String auteur, Instant ecritA, String texte) {
    }

    public record VueOrientation(String identifiant, String demande, String nomUsager, VueEquipe emettrice,
                                 String typeDeDestinataire, VueEquipe destinataire, String motif, String statut,
                                 String libelleStatut, String proposeePar, Instant proposeeA, String reponduePar,
                                 Instant reponduA, String motifDeReponse, boolean peutRepondre, boolean peutRetirer,
                                 List<VueCommentaire> commentaires) {
    }

    @Journalise(ActeJournalise.ORIENTER_UNE_DEMANDE)
    public VueOrientation orienter(ContexteAutorisation contexte, String demande, UUID equipe, String motif) {
        AccesAuxDemandes.exigerLOrientation(contexte);
        DemandeDeService orientee = acces.demande(contexte, demande, AccesAuxDemandes.ORIENTER);
        Equipe destinataire = acces.equipeActive(contexte, equipe);
        if (orientations.deLaDemande(contexte, orientee.identifiant()).stream()
                .anyMatch(OrientationDeDemande::estEnAttenteDeReponse)) {
            throw new RegleMetierViolee("Une orientation de cette demande attend déjà sa réponse.");
        }
        OrientationDeDemande orientation = OrientationDeDemande.proposer(acces.sources().identifiants().get(), orientee,
                new Destinataire.Equipe(destinataire.identifiant()), motif,
                new OrientationDeDemande.Proposition(contexte.identifiantUtilisateur(), acces.maintenant(contexte)));
        orientations.proposer(orientation);
        return vues(contexte, List.of(orientation)).getFirst();
    }

    /**
     * Accepte ou refuse l'orientation, au nom de l'équipe destinataire; ou la retire, au nom de
     * l'émettrice. Une seule réponse : une orientation déjà répondue ne se répond plus.
     *
     * @param statut {@code ACCEPTEE}, {@code REFUSEE} ou {@code RETIREE}
     */
    @Journalise(ActeJournalise.REPONDRE_A_UNE_ORIENTATION)
    public VueOrientation repondre(ContexteAutorisation contexte, String orientation, String statut, String motif) {
        AccesAuxDemandes.exigerLOrientation(contexte);
        OrientationDeDemande lue = charger(contexte, orientation);
        StatutDOrientation decision = decision(statut);
        IdentifiantEquipe repondante = decision == StatutDOrientation.RETIREE ? lue.emettrice() : destinataire(lue);
        acces.exigerLaPortee(contexte, AccesAuxDemandes.ORIENTER, repondante);
        OrientationDeDemande repondue = lue.repondre(new OrientationDeDemande.Reponse(decision,
                contexte.identifiantUtilisateur(), acces.maintenant(contexte), motif));
        // Tout est vérifié avant la première écriture : la demande confiée au destinataire d'abord, en
        // mémoire, puis la réponse inscrite sous condition, puis la demande — aucun geste à moitié fait.
        Optional<DemandeDeService> confiee = Optional.empty();
        if (decision == StatutDOrientation.ACCEPTEE) {
            DemandeDeService demande = acces.sources().demandes().demande(contexte, lue.demande())
                    .orElseThrow(() -> new RessourceIntrouvable("Demande introuvable : " + lue.demande()));
            demande.confierA(repondante, lue.motif(), acces.acte(contexte));
            confiee = Optional.of(demande);
        }
        if (!orientations.repondre(repondue)) {
            throw new RegleMetierViolee("Cette orientation vient de recevoir une autre réponse : rechargez.");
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
                .orElseThrow(() -> new RessourceIntrouvable("Orientation introuvable : " + identifiant));
        if (!acces.couvre(contexte, AccesAuxDemandes.ORIENTER, lue.emettrice())
                && !acces.couvre(contexte, AccesAuxDemandes.ORIENTER, destinataire(lue))) {
            throw new RessourceIntrouvable("Orientation introuvable : " + identifiant);
        }
        return lue;
    }

    private static IdentifiantEquipe destinataire(OrientationDeDemande orientation) {
        return switch (orientation.destinataire()) {
            case Destinataire.Equipe equipe -> equipe.equipe();
        };
    }

    private static StatutDOrientation decision(String statut) {
        for (StatutDOrientation possible : List.of(StatutDOrientation.ACCEPTEE, StatutDOrientation.REFUSEE,
                StatutDOrientation.RETIREE)) {
            if (possible.name().equals(statut)) {
                return possible;
            }
        }
        throw new RegleMetierViolee("Réponse inconnue : « %s »; attendue : ACCEPTEE, REFUSEE ou RETIREE."
                .formatted(statut));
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
                redaction.equipe(o.emettrice()), o.destinataire().type(), redaction.equipe(destinataire(o)), o.motif(),
                o.statut().name(), o.statut().libelle(), o.proposition().par(), o.proposition().le(),
                reponse.map(OrientationDeDemande.Reponse::par).orElse(null),
                reponse.map(OrientationDeDemande.Reponse::le).orElse(null),
                reponse.map(OrientationDeDemande.Reponse::motif).orElse(null),
                enAttente && acces.couvre(contexte, AccesAuxDemandes.ORIENTER, destinataire(o)),
                enAttente && acces.couvre(contexte, AccesAuxDemandes.ORIENTER, o.emettrice()), commentaires);
    }
}
