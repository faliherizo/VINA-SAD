package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.partenaire.AccesAuxPartenaires.AuPortail;
import ca.vinaitsolution.telesoin.domain.demande.CommentaireDOrientation;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.Destinataire;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.StatutDOrientation;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partenaire.CompteDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.CoteDeLEchange;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.partenaire.EchangeAvecUnPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.HistoriqueDesEchanges;
import ca.vinaitsolution.telesoin.domain.partenaire.HistoriqueDesEchanges.FaitsDuMandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.MessageDeMandat;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDEchange;
import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires.PieceDecrite;
import ca.vinaitsolution.telesoin.domain.partenaire.Signalement;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * L'historique des échanges avec les partenaires, par demande de service (critères 8.2 et 8.4, addenda 2, Q21,
 * US-599) : une seule chronologie — qui (personne et organisation), quand, quoi — des orientations et de leurs
 * réponses, des commentaires, des messages, des signalements, des pièces partagées ou déposées et des fins de mandat.
 *
 * <p>L'établissement la lit depuis la demande, pour les orientations que la portée d'équipe de la personne couvre. Le
 * partenaire la lit depuis une orientation qui lui est adressée, bornée à ses propres échanges et aux fonctions que son
 * type ouvre. Sans consentement de l'usager au partage avec les partenaires, chaque échange reste daté et imputé, son
 * contenu caché. Rien ne s'y écrit : chaque fait est déjà gardé, en ajout seul, par le module qui le porte.
 */
public class ConsulterLHistoriqueDesEchanges {

    static final String PARTENAIRE_RETIRE = "Partenaire retiré du répertoire";

    private final AccesAuxPartenaires acces;
    private final DepotPartagesDePieces partages;
    private final DepotPiecesDeposees depots;
    private final PiecesPourLesPartenaires pieces;

    public ConsulterLHistoriqueDesEchanges(SourcesDesPartenaires sources, DepotPartagesDePieces partages,
                                           DepotPiecesDeposees depots, PiecesPourLesPartenaires pieces) {
        this.acces = new AccesAuxPartenaires(sources);
        this.partages = partages;
        this.depots = depots;
        this.pieces = pieces;
    }

    /**
     * Un échange, lisible tel quel.
     *
     * @param nature       la valeur de {@link NatureDEchange}, que l'interface traduit
     * @param auteur       l'identifiant de connexion de la personne
     * @param personne     son nom d'affichage, ou son identifiant si le compte n'est plus lisible
     * @param organisation le partenaire, ou l'équipe de l'établissement qui suit l'orientation
     * @param contenu      le texte, le motif ou le titre de la pièce; aucun s'il est caché ou que le fait n'en porte pas
     */
    public record VueEchange(Instant le, String nature, String cote, String auteur, String personne,
                             String organisation, String mandat, String contenu) {
    }

    /**
     * L'historique d'une demande.
     *
     * @param contenuRetenu vrai si l'usager n'admet pas le partage avec les partenaires : les contenus sont cachés
     */
    public record VueHistoriqueDesEchanges(String demande, boolean contenuRetenu, List<VueEchange> echanges) {
    }

    @Journalise(ActeJournalise.CONSULTER_L_HISTORIQUE_DES_ECHANGES)
    public VueHistoriqueDesEchanges deLaDemande(ContexteAutorisation contexte, String demande) {
        AccesAuxPartenaires.exigerLaConsultationDesMandats(contexte);
        DemandeDeService lue = acces.sources().ailleurs().demandes()
                .demande(contexte, AccesAuxPartenaires.cle(demande, "Demande"))
                .filter(trouvee -> trouvee.etablissement().equals(contexte.etablissement()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.demande-introuvable",
                        "Demande introuvable : {{lue}}", ParametreDeRefus.texte("lue", String.valueOf(demande))));
        PorteeDeLecture portee = acces.porteeDe(contexte, AccesAuxPartenaires.CONSULTER_LES_MANDATS);
        List<OrientationDeDemande> orientations = acces.sources().ailleurs().orientations()
                .deLaDemande(contexte, lue.identifiant()).stream()
                .filter(orientation -> orientation.destinataire() instanceof Destinataire.Partenaire)
                .filter(orientation -> portee.couvre(Optional.of(orientation.emettrice()))).toList();
        List<Mandat> mandats = orientations.stream().map(ConsulterLHistoriqueDesEchanges::partenaireDe).distinct()
                .flatMap(partenaire -> acces.sources().mandats().duPartenaire(contexte, partenaire).stream())
                .filter(mandat -> mandat.demande().equals(lue.identifiant()))
                .filter(mandat -> portee.couvre(Optional.of(mandat.equipe()))).toList();
        HistoriqueDesEchanges historique = composer(contexte, orientations, mandats, lue.usager());
        boolean admis = acces.admetLePartage(contexte, lue.usager());
        return vue(contexte, lue.identifiant(), !admis,
                admis ? historique.chronologie() : historique.chronologieSansContenu());
    }

    /** Depuis une orientation reçue : l'historique de sa demande, borné au partenaire de la personne. */
    @Journalise(ActeJournalise.CONSULTER_L_HISTORIQUE_DES_ECHANGES_AU_PORTAIL)
    public VueHistoriqueDesEchanges auPortail(ContexteAutorisation contexte, String orientation) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        AuPortail auPortail = acces.exigerLePortailOuvert(contexte);
        UUID partenaire = auPortail.partenaire().identifiant();
        OrientationDeDemande recue = acces.sources().ailleurs().orientations()
                .orientation(contexte, AccesAuxPartenaires.cle(orientation, "Orientation"))
                .filter(lue -> lue.destinataire().equals(new Destinataire.Partenaire(partenaire)))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.orientation-introuvable",
                        "Orientation introuvable : {{orientation}}",
                        ParametreDeRefus.texte("orientation", String.valueOf(orientation))));
        List<OrientationDeDemande> orientations = acces.sources().ailleurs().orientations()
                .duPartenaire(contexte, partenaire).stream()
                .filter(lue -> lue.demande().equals(recue.demande())).toList();
        List<Mandat> mandats = acces.sources().mandats().duPartenaire(contexte, partenaire).stream()
                .filter(mandat -> mandat.demande().equals(recue.demande())).toList();
        boolean consenti = acces.admetLePartage(contexte, recue.usager());
        return vue(contexte, recue.demande(), !consenti, composer(contexte, orientations, mandats, recue.usager())
                .auPortail(partenaire, auPortail.regles(), consenti, acces.maintenant(contexte)));
    }

    private HistoriqueDesEchanges composer(ContexteAutorisation contexte, List<OrientationDeDemande> orientations,
                                           List<Mandat> mandats, IdentifiantUsager usager) {
        Set<String> comptesDesPartenaires = orientations.stream().map(ConsulterLHistoriqueDesEchanges::partenaireDe)
                .distinct().flatMap(partenaire -> acces.sources().partenaires().comptes(contexte, partenaire).stream())
                .map(CompteDePartenaire::compte).collect(Collectors.toSet());
        Map<UUID, OrientationDeDemande> parIdentifiant = orientations.stream()
                .collect(Collectors.toMap(OrientationDeDemande::identifiant, orientation -> orientation));
        HistoriqueDesEchanges historique = HistoriqueDesEchanges.vide();
        for (OrientationDeDemande orientation : orientations) {
            historique = avecLOrientation(historique, orientation);
        }
        for (CommentaireDOrientation commentaire : acces.sources().ailleurs().orientations()
                .commentaires(contexte, parIdentifiant.keySet())) {
            OrientationDeDemande commentee = parIdentifiant.get(commentaire.orientation());
            historique = historique.avec(new EchangeAvecUnPartenaire(commentaire.ecritA(), NatureDEchange.COMMENTAIRE,
                    commentaire.auteur(), comptesDesPartenaires.contains(commentaire.auteur())
                    ? CoteDeLEchange.PARTENAIRE : CoteDeLEchange.ETABLISSEMENT, partenaireDe(commentee),
                    commentee.emettrice(), Optional.empty(), Optional.of(commentaire.texte())));
        }
        return avecLesMandats(contexte, historique, mandats, usager);
    }

    private HistoriqueDesEchanges avecLesMandats(ContexteAutorisation contexte, HistoriqueDesEchanges depart,
                                                 List<Mandat> mandats, IdentifiantUsager usager) {
        List<UUID> identifiants = mandats.stream().map(Mandat::identifiant).toList();
        Map<UUID, List<MessageDeMandat>> messages = acces.sources().mandats().messages(contexte, identifiants).stream()
                .collect(Collectors.groupingBy(MessageDeMandat::mandat));
        Map<UUID, List<Signalement>> signalements = acces.sources().mandats().signalements(contexte, identifiants)
                .stream().collect(Collectors.groupingBy(Signalement::mandat));
        Map<UUID, List<PartageDePiece>> partagesLus = partages.desMandats(contexte, identifiants).stream()
                .collect(Collectors.groupingBy(PartageDePiece::mandat));
        Map<UUID, List<PieceDeposeeParLePartenaire>> deposees = depots.desMandats(contexte, identifiants).stream()
                .collect(Collectors.groupingBy(PieceDeposeeParLePartenaire::mandat));
        HistoriqueDesEchanges historique = depart;
        for (Mandat mandat : mandats) {
            UUID cle = mandat.identifiant();
            historique = historique.avecLeMandat(new FaitsDuMandat(mandat, messages.getOrDefault(cle, List.of()),
                    signalements.getOrDefault(cle, List.of()), partagesLus.getOrDefault(cle, List.of()),
                    deposees.getOrDefault(cle, List.of())),
                    piece -> pieces.piece(contexte, usager, piece).map(PieceDecrite::titre));
        }
        return historique;
    }

    /** La proposition, puis la réponse unique : le partenaire accepte ou refuse, l'établissement retire. */
    private static HistoriqueDesEchanges avecLOrientation(HistoriqueDesEchanges historique,
                                                          OrientationDeDemande orientation) {
        UUID partenaire = partenaireDe(orientation);
        HistoriqueDesEchanges propose = historique.avec(new EchangeAvecUnPartenaire(orientation.proposition().le(),
                NatureDEchange.ORIENTATION_PROPOSEE, orientation.proposition().par(), CoteDeLEchange.ETABLISSEMENT,
                partenaire, orientation.emettrice(), Optional.empty(), Optional.of(orientation.motif())));
        return orientation.reponseDonnee().map(reponse -> {
            NatureDEchange nature = reponse.statut() == StatutDOrientation.ACCEPTEE
                    ? NatureDEchange.ORIENTATION_ACCEPTEE : reponse.statut() == StatutDOrientation.REFUSEE
                    ? NatureDEchange.ORIENTATION_REFUSEE : NatureDEchange.ORIENTATION_RETIREE;
            CoteDeLEchange cote = nature == NatureDEchange.ORIENTATION_RETIREE ? CoteDeLEchange.ETABLISSEMENT
                    : CoteDeLEchange.PARTENAIRE;
            return propose.avec(new EchangeAvecUnPartenaire(reponse.le(), nature, reponse.par(), cote, partenaire,
                    orientation.emettrice(), Optional.empty(), Optional.ofNullable(reponse.motif())));
        }).orElse(propose);
    }

    private static UUID partenaireDe(OrientationDeDemande orientation) {
        return ((Destinataire.Partenaire) orientation.destinataire()).partenaire();
    }

    private VueHistoriqueDesEchanges vue(ContexteAutorisation contexte, UUID demande, boolean contenuRetenu,
                                         List<EchangeAvecUnPartenaire> lignes) {
        RedactionDesPartenaires redaction = new RedactionDesPartenaires(acces, contexte);
        Map<UUID, String> partenaires = new HashMap<>();
        Map<String, String> personnes = new HashMap<>();
        return new VueHistoriqueDesEchanges(demande.toString(), contenuRetenu, lignes.stream().map(ligne ->
                new VueEchange(ligne.le(), ligne.nature().name(), ligne.cote().name(), ligne.auteur(),
                        personnes.computeIfAbsent(ligne.auteur(), auteur -> personne(contexte, auteur)),
                        ligne.cote() == CoteDeLEchange.PARTENAIRE
                                ? partenaires.computeIfAbsent(ligne.partenaire(), id -> partenaire(contexte, id))
                                : redaction.equipe(ligne.equipe()).libelle(),
                        ligne.mandat().map(UUID::toString).orElse(null), ligne.contenu().orElse(null))).toList());
    }

    private String personne(ContexteAutorisation contexte, String auteur) {
        return acces.sources().ailleurs().comptes().parIdentifiantDeConnexion(auteur)
                .filter(compte -> compte.etablissement().equals(contexte.etablissement()))
                .map(CompteUtilisateur::nomAffichage).orElse(auteur);
    }

    private String partenaire(ContexteAutorisation contexte, UUID partenaire) {
        return acces.sources().partenaires().partenaire(contexte, partenaire).map(Partenaire::fiche)
                .map(fiche -> fiche.nom()).orElse(PARTENAIRE_RETIRE);
    }
}
