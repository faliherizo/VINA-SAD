package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.partenaire.AccesAuxPartenaires.AuPortail;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueAvis;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueChoix;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueCommentaire;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueOrientationRecue;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VuePortail;
import ca.vinaitsolution.telesoin.domain.demande.CommentaireDOrientation;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.Destinataire;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.StatutDOrientation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partenaire.CoteDeLEchange;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.FilDesAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.MessageDeMandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.RenseignementDuDossier;
import ca.vinaitsolution.telesoin.domain.partenaire.Signalement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Le portail du partenaire (critères 2.4, 8.2, 8.4, 8.5 et 8.6 du Devis, ADR-0047) : ses avis, les demandes
 * qui lui sont orientées — à accepter ou refuser, et à commenter —, et ses mandats, sur lesquels il échange
 * avec l'établissement et signale les écarts ou événements nécessitant un suivi.
 *
 * <p>Il n'agit qu'au nom du partenaire auquel son compte est rattaché et ne voit que ce qui lui est confié.
 * Accepter une orientation lui confie un mandat, sous l'entente en vigueur qui couvre le service; la demande
 * reste à l'équipe qui l'a orientée. Ce qui nomme un usager ne se lit et ne s'écrit que tant que l'usager
 * admet le partage avec les partenaires (finalité de consentement, ADR-0028).
 */
public class PortailDuPartenaire {

    private final AccesAuxPartenaires acces;
    private final SourcesDesAvis sourcesDesAvis;

    /** @param sourcesDesAvis les modifications de l'établissement dont le portail avise (US-617, ADR-0218) */
    public PortailDuPartenaire(SourcesDesPartenaires sources, SourcesDesAvis sourcesDesAvis) {
        this.acces = new AccesAuxPartenaires(sources);
        this.sourcesDesAvis = sourcesDesAvis;
    }

    @Journalise(ActeJournalise.CONSULTER_LE_PORTAIL_PARTENAIRE)
    public VuePortail consulter(ContexteAutorisation contexte) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        return portail(contexte, acces.exigerLePortailOuvert(contexte));
    }

    /**
     * Accepte ou refuse, au nom du partenaire, une orientation qui lui est adressée. L'acceptation lui confie un
     * mandat; elle exige une entente en vigueur qui couvre le service et le consentement de l'usager au partage.
     *
     * @param statut {@code ACCEPTEE} ou {@code REFUSEE}
     */
    @Journalise(ActeJournalise.REPONDRE_A_UNE_ORIENTATION_PAR_LE_PARTENAIRE)
    public VuePortail repondre(ContexteAutorisation contexte, String orientation, String statut, String motif) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        AuPortail auPortail = acces.exigerLaFonction(contexte, FonctionDuPortail.ORIENTATIONS);
        Partenaire partenaire = auPortail.partenaire();
        OrientationDeDemande lue = orientationRecue(contexte, orientation, partenaire);
        StatutDOrientation decision = decision(statut);
        Instant maintenant = acces.maintenant(contexte);
        Optional<Mandat> mandat = decision == StatutDOrientation.ACCEPTEE
                ? Optional.of(mandat(contexte, partenaire, lue, maintenant)) : Optional.empty();
        OrientationDeDemande repondue = lue.repondre(new OrientationDeDemande.Reponse(decision,
                contexte.identifiantUtilisateur(), maintenant, motif));
        if (!acces.sources().ailleurs().orientations().repondre(repondue)) {
            throw new RegleMetierViolee("refus.application.partenaire.orientation-vient-recevoir-autre-reponse",
                    "Cette orientation vient de recevoir une autre réponse : rechargez.");
        }
        mandat.ifPresent(acces.sources().mandats()::confier);
        return portail(contexte, auPortail);
    }

    @Journalise(ActeJournalise.COMMENTER_UNE_ORIENTATION_PAR_LE_PARTENAIRE)
    public VuePortail commenter(ContexteAutorisation contexte, String orientation, String texte) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        AuPortail auPortail = acces.exigerLaFonction(contexte, FonctionDuPortail.ORIENTATIONS);
        OrientationDeDemande lue = orientationRecue(contexte, orientation, auPortail.partenaire());
        acces.exigerLePartage(contexte, lue.usager());
        acces.sources().ailleurs().orientations().commenter(new CommentaireDOrientation(acces.nouvelIdentifiant(),
                lue.identifiant(), contexte.identifiantUtilisateur(), acces.maintenant(contexte), texte));
        return portail(contexte, auPortail);
    }

    @Journalise(ActeJournalise.ECRIRE_A_L_ETABLISSEMENT)
    public VuePortail ecrire(ContexteAutorisation contexte, String mandat, String texte) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        AuPortail auPortail = acces.exigerLaFonction(contexte, FonctionDuPortail.MESSAGES);
        Mandat lu = mandatOuvert(contexte, mandat, auPortail);
        acces.sources().mandats().ecrire(new MessageDeMandat(acces.nouvelIdentifiant(), lu.identifiant(),
                contexte.identifiantUtilisateur(), CoteDeLEchange.PARTENAIRE, acces.maintenant(contexte), texte));
        return portail(contexte, auPortail);
    }

    /** Signale un écart ou un événement nécessitant un suivi (critère 8.5), sur un mandat en cours. */
    @Journalise(ActeJournalise.SIGNALER_UN_ECART_OU_UN_EVENEMENT)
    public VuePortail signaler(ContexteAutorisation contexte, String mandat, UUID nature, String description) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        AuPortail auPortail = acces.exigerLaFonction(contexte, FonctionDuPortail.SIGNALEMENTS);
        Mandat lu = mandatOuvert(contexte, mandat, auPortail);
        IdentifiantValeur laNature = acces.sources().referentiels().exigerActive(contexte.etablissement(),
                ReferentielsDesPartenaires.NATURE_DE_SIGNALEMENT, nature).id();
        acces.sources().mandats().signaler(new Signalement(acces.nouvelIdentifiant(), lu.identifiant(), laNature,
                description, contexte.identifiantUtilisateur(), acces.maintenant(contexte), Optional.empty()));
        return portail(contexte, auPortail);
    }

    private Mandat mandatOuvert(ContexteAutorisation contexte, String mandat, AuPortail auPortail) {
        Mandat lu = acces.mandatDuPartenaire(contexte, mandat, auPortail.partenaire());
        lu.exigerEnCours();
        auPortail.regles().exigerLeMandatDansLaDuree(lu.confieLe(), acces.maintenant(contexte));
        acces.exigerLePartage(contexte, lu.usager());
        return lu;
    }

    /** Le mandat que l'acceptation confie : sous l'entente en vigueur qui couvre le service demandé. */
    private Mandat mandat(ContexteAutorisation contexte, Partenaire partenaire, OrientationDeDemande lue,
                          Instant maintenant) {
        acces.exigerLePartage(contexte, lue.usager());
        DemandeDeService demande = acces.sources().ailleurs().demandes().demande(contexte, lue.demande())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.demande-introuvable",
                        "Demande introuvable : {{lue}}",
                        ParametreDeRefus.texte("lue", String.valueOf(lue.demande()))));
        IdentifiantValeur service = demande.rattachements().service();
        EntenteDePartenariat entente = acces.sources().partenaires().ententes(contexte, partenaire.identifiant())
                .stream().filter(candidate -> candidate.couvre(service, acces.aujourdhui(contexte))).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.application.partenaire.aucune-entente-vigueur-couvre-service",
                        "Aucune entente en vigueur ne couvre ce service : "
                        + "l'établissement doit la renouveler avant que vous puissiez accepter."));
        return new Mandat(acces.nouvelIdentifiant(), contexte.etablissement(), partenaire.identifiant(),
                entente.identifiant(), lue.identifiant(), lue.demande(), lue.usager(), lue.emettrice(), service,
                contexte.identifiantUtilisateur(), maintenant, Optional.empty());
    }

    private OrientationDeDemande orientationRecue(ContexteAutorisation contexte, String orientation,
                                                  Partenaire partenaire) {
        Destinataire attendu = new Destinataire.Partenaire(partenaire.identifiant());
        return acces.sources().ailleurs().orientations()
                .orientation(contexte, AccesAuxPartenaires.cle(orientation, "Orientation"))
                .filter(lue -> lue.destinataire().equals(attendu))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.orientation-introuvable",
                        "Orientation introuvable : {{orientation}}",
                        ParametreDeRefus.texte("orientation", String.valueOf(orientation))));
    }

    private static StatutDOrientation decision(String statut) {
        if (StatutDOrientation.ACCEPTEE.name().equals(statut)) {
            return StatutDOrientation.ACCEPTEE;
        }
        if (StatutDOrientation.REFUSEE.name().equals(statut)) {
            return StatutDOrientation.REFUSEE;
        }
        throw new RegleMetierViolee("refus.application.partenaire.reponse-inconnue-attendue-acceptee-refusee",
                "Réponse inconnue : « {{statut}} »; attendue : ACCEPTEE ou REFUSEE.",
                ParametreDeRefus.texte("statut", String.valueOf(statut)));
    }

    /**
     * Le portail tel que les règles du type le montrent (ADR-0141) : les fonctions ouvertes, les orientations si le
     * type les reçoit, les mandats et ce que le type en voit.
     */
    private VuePortail portail(ContexteAutorisation contexte, AuPortail auPortail) {
        Partenaire partenaire = auPortail.partenaire();
        ReglesDuTypeDePartenaire regles = auPortail.regles();
        RedactionDesPartenaires redaction = RedactionDesPartenaires.auPortail(acces, contexte, regles);
        VueChoix nom = new VueChoix(partenaire.identifiant().toString(), partenaire.fiche().nom());
        List<OrientationDeDemande> orientations = regles.ouvre(FonctionDuPortail.ORIENTATIONS)
                ? acces.sources().ailleurs().orientations().duPartenaire(contexte, partenaire.identifiant()) : List.of();
        List<Mandat> mandats = acces.sources().mandats().duPartenaire(contexte, partenaire.identifiant());
        List<EntenteDePartenariat> ententes = acces.sources().partenaires().ententes(contexte, partenaire.identifiant());
        Instant maintenant = acces.maintenant(contexte);
        AvisDuPortail avis = new AvisDuPortail(acces, contexte, maintenant, sourcesDesAvis);
        return new VuePortail(nom, Arrays.stream(FonctionDuPortail.values()).filter(regles::ouvre).map(Enum::name)
                .toList(),
                avis.composer(partenaire.identifiant(), orientations, mandats, ententes).stream()
                        .map(un -> new VueAvis(un.nature().name(), un.nature().libelle(), un.nature().actionRequise(),
                                un.le(), un.reference())).toList(),
                orientationsRecentes(contexte, redaction, orientations, maintenant),
                redaction.mandats(mandats, id -> nom), regles.ouvre(FonctionDuPortail.SIGNALEMENTS)
                        ? redaction.naturesDeSignalement() : List.of());
    }

    /** Celles qui attendent une réponse, et celles répondues dans la fenêtre des avis. */
    private List<VueOrientationRecue> orientationsRecentes(ContexteAutorisation contexte,
                                                           RedactionDesPartenaires redaction,
                                                           List<OrientationDeDemande> orientations, Instant maintenant) {
        Instant depuis = maintenant.minus(FilDesAvis.FENETRE);
        List<OrientationDeDemande> retenues = orientations.stream().filter(o -> o.reponseDonnee()
                .map(reponse -> !reponse.le().isBefore(depuis)).orElse(true)).toList();
        Map<UUID, List<VueCommentaire>> commentaires = acces.sources().ailleurs().orientations()
                .commentaires(contexte, retenues.stream().map(OrientationDeDemande::identifiant).toList()).stream()
                .collect(Collectors.groupingBy(CommentaireDOrientation::orientation, Collectors.mapping(
                        c -> new VueCommentaire(c.auteur(), c.ecritA(), c.texte()), Collectors.toList())));
        return retenues.stream().map(o -> orientation(contexte, redaction, o,
                commentaires.getOrDefault(o.identifiant(), List.of()))).toList();
    }

    private VueOrientationRecue orientation(ContexteAutorisation contexte, RedactionDesPartenaires redaction,
                                            OrientationDeDemande o, List<VueCommentaire> commentaires) {
        boolean admis = acces.admetLePartage(contexte, o.usager());
        Optional<DemandeDeService> demande = admis ? redaction.demande(o.demande()) : Optional.empty();
        Optional<OrientationDeDemande.Reponse> reponse = o.reponseDonnee();
        return new VueOrientationRecue(o.identifiant().toString(), redaction.nomAuPortail(o.usager(), admis),
                demande.map(d -> redaction.valeur(d.rattachements().service())).orElse(null),
                demande.filter(d -> redaction.montre(RenseignementDuDossier.OBJET_DE_LA_DEMANDE))
                        .map(DemandeDeService::objet).orElse(null),
                admis && redaction.montre(RenseignementDuDossier.MOTIF_DE_L_ORIENTATION) ? o.motif() : null,
                o.proposition().le(), demande.filter(d -> redaction.montre(RenseignementDuDossier.ECHEANCE))
                        .flatMap(DemandeDeService::echeance).orElse(null), o.statut().name(),
                o.statut().libelle(), reponse.map(OrientationDeDemande.Reponse::motif).orElse(null), admis,
                admis ? commentaires : List.of());
    }
}
