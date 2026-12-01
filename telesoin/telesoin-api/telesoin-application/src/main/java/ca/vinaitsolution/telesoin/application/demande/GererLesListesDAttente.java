package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueEquipe;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.domain.demande.ChangementDePriorite;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.DepotListesDAttente;
import ca.vinaitsolution.telesoin.domain.demande.InscriptionEnListeDAttente;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Listes d'attente par service (critère 2.5 du Devis, ADR-0029) : inscrire une demande sur la liste
 * de son service, lire la liste d'un service rangée par priorité puis par ancienneté avec le délai
 * d'attente de chacun, changer une priorité avec motif — chaque changement conservé en ajout seul —,
 * et sortir une inscription de la liste.
 */
public class GererLesListesDAttente {

    private final AccesAuxDemandes acces;
    private final DepotListesDAttente listes;

    public GererLesListesDAttente(SourcesDesDemandes sources, DepotListesDAttente listes) {
        this.acces = new AccesAuxDemandes(sources);
        this.listes = listes;
    }

    /** Une inscription telle que la liste la montre : qui, depuis quand, à quelle priorité, et l'attente. */
    public record VueInscription(String identifiant, String demande, String usager, String nomUsager,
                                 VueChoix service, VueChoix priorite, boolean urgente, VueEquipe equipe,
                                 Instant inscriteA, String inscritePar, long joursDAttente, boolean active,
                                 String sortiePar, Instant sortieA, String motifDeSortie) {
    }

    public record VueChangement(VueChoix avant, VueChoix apres, String auteur, Instant survenuA, String motif) {
    }

    @Journalise(ActeJournalise.INSCRIRE_EN_LISTE_D_ATTENTE)
    public VueInscription inscrire(ContexteAutorisation contexte, String demande) {
        AccesAuxDemandes.exigerLaGestionDesListes(contexte);
        DemandeDeService inscrite = acces.demande(contexte, demande, AccesAuxDemandes.GERER_LES_LISTES);
        if (listes.activeDe(contexte, inscrite.identifiant()).isPresent()) {
            throw new RegleMetierViolee("refus.application.demande.demande-deja-inscrite-liste-attente-son-service",
                    "Cette demande est déjà inscrite sur la liste d'attente de son service.");
        }
        InscriptionEnListeDAttente inscription = InscriptionEnListeDAttente.inscrire(
                acces.sources().identifiants().get(), inscrite, acces.sources().identifiants().get(),
                contexte.identifiantUtilisateur(), acces.maintenant(contexte));
        listes.enregistrer(inscription);
        return vue(new RedactionDesVues(acces, contexte), inscription);
    }

    /** La liste d'attente d'un service, dans la portée de la personne. */
    @Journalise(ActeJournalise.CONSULTER_LA_FILE_DES_DEMANDES)
    public Page<VueInscription> liste(ContexteAutorisation contexte, UUID service, Pagination pagination) {
        AccesAuxDemandes.exigerLaConsultationDesListes(contexte);
        IdentifiantValeur leService = acces.sources().referentiels().referentiel(contexte.etablissement(),
                ReferentielsDeLOrganisation.SERVICE_OFFERT).valeur(new IdentifiantValeur(exiger(service))).id();
        Page<InscriptionEnListeDAttente> page = listes.liste(contexte, leService,
                acces.porteeDe(contexte, AccesAuxDemandes.CONSULTER_LES_LISTES), pagination);
        RedactionDesVues redaction = new RedactionDesVues(acces, contexte);
        redaction.nommer(page.elements().stream().map(i -> i.fiche().usager()).toList());
        return page.transformer(inscription -> vue(redaction, inscription));
    }

    @Journalise(ActeJournalise.CHANGER_LA_PRIORITE_EN_ATTENTE)
    public VueInscription changerDePriorite(ContexteAutorisation contexte, String inscription, UUID priorite,
                                            String motif) {
        AccesAuxDemandes.exigerLaGestionDesListes(contexte);
        InscriptionEnListeDAttente lue = charger(contexte, inscription, AccesAuxDemandes.GERER_LES_LISTES);
        IdentifiantValeur nouvelle = acces.sources().referentiels()
                .exigerActive(contexte.etablissement(), ReferentielsDesDemandes.PRIORITE, priorite).id();
        lue.changerDePriorite(nouvelle, motif, new ChangementDePriorite.Auteur(acces.sources().identifiants().get(),
                contexte.identifiantUtilisateur(), acces.maintenant(contexte)));
        listes.enregistrer(lue);
        return vue(new RedactionDesVues(acces, contexte), lue);
    }

    @Journalise(ActeJournalise.SORTIR_DE_LA_LISTE_D_ATTENTE)
    public VueInscription sortir(ContexteAutorisation contexte, String inscription, String motif) {
        AccesAuxDemandes.exigerLaGestionDesListes(contexte);
        InscriptionEnListeDAttente lue = charger(contexte, inscription, AccesAuxDemandes.GERER_LES_LISTES);
        lue.sortir(new InscriptionEnListeDAttente.Sortie(contexte.identifiantUtilisateur(), acces.maintenant(contexte),
                motif));
        listes.enregistrer(lue);
        return vue(new RedactionDesVues(acces, contexte), lue);
    }

    /** L'historique des priorités d'une inscription, depuis son inscription, en ajout seul. */
    @Journalise(ActeJournalise.CONSULTER_UNE_DEMANDE)
    public List<VueChangement> historique(ContexteAutorisation contexte, String inscription) {
        AccesAuxDemandes.exigerLaConsultationDesListes(contexte);
        InscriptionEnListeDAttente lue = charger(contexte, inscription, AccesAuxDemandes.CONSULTER_LES_LISTES);
        ValeursDesDemandes valeurs = ValeursDesDemandes.charger(acces.sources().referentiels(),
                contexte.etablissement());
        return listes.historique(contexte, lue.identifiant()).stream()
                .map(c -> new VueChangement(c.avant() == null ? null : valeurs.choix(c.avant()), valeurs.choix(c.apres()),
                        c.auteur(), c.survenuA(), c.motif()))
                .toList();
    }

    private InscriptionEnListeDAttente charger(ContexteAutorisation contexte, String identifiant, String permission) {
        InscriptionEnListeDAttente lue = listes.inscription(contexte, AccesAuxDemandes.cle(identifiant))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.demande.inscription-introuvable",
                        "Inscription introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        if (!acces.couvre(contexte, permission, lue.fiche().equipe())) {
            throw new RessourceIntrouvable("refus.application.demande.inscription-introuvable",
                    "Inscription introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
        return lue;
    }

    private VueInscription vue(RedactionDesVues redaction, InscriptionEnListeDAttente inscription) {
        InscriptionEnListeDAttente.Fiche fiche = inscription.fiche();
        var sortie = inscription.sortie();
        return new VueInscription(fiche.identifiant().toString(), fiche.demande().toString(), fiche.usager().toString(),
                redaction.nomDe(fiche.usager()), redaction.valeurs().choix(fiche.service()),
                redaction.valeurs().choix(inscription.priorite()), redaction.valeurs().estUrgente(inscription.priorite()),
                redaction.equipe(fiche.equipe()), fiche.inscriteA(), fiche.inscritePar(),
                inscription.delaiDAttente(redaction.maintenant()).toDays(), inscription.estActive(),
                sortie.map(InscriptionEnListeDAttente.Sortie::par).orElse(null),
                sortie.map(InscriptionEnListeDAttente.Sortie::le).orElse(null),
                sortie.map(InscriptionEnListeDAttente.Sortie::motif).orElse(null));
    }

    private static UUID exiger(UUID service) {
        if (service == null) {
            throw new RegleMetierViolee("refus.application.demande.liste-attente-celle-service-choisissez",
                    "Une liste d'attente est celle d'un service : choisissez-le.");
        }
        return service;
    }
}
