package ca.vinaitsolution.telesoin.application.analytique;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.DepotRapportsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.RapportAnalytique;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Les rapports composés dans le constructeur et enregistrés (critère 11.3 du Devis, ADR-0098).
 *
 * <p>Comme les vues de rapport (ADR-0034) : chacun enregistre les siens; les partager à l'établissement est le droit
 * {@code rapports.vues.partager}; un rapport ne garde que sa définition, qui se rejoue sous les droits de qui
 * l'ouvre. Un rapport que la personne ne voit pas est « introuvable », pour n'en confirmer l'existence à personne.
 */
public class GererLesRapportsAnalytiques {

    private final DepotRapportsAnalytiques rapports;
    private final ActivationsAnalytiques activations;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public GererLesRapportsAnalytiques(DepotRapportsAnalytiques rapports, ActivationsAnalytiques activations,
                                       Clock horloge, Supplier<UUID> identifiants) {
        this.rapports = rapports;
        this.activations = activations;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    @Journalise(ActeJournalise.CONSULTER_LES_VUES_ANALYTIQUES)
    public List<RapportAnalytique> lister(ContexteAutorisation contexte) {
        exigerLeConstructeur(contexte);
        return rapports.visibles(contexte.etablissement(), contexte.identifiantUtilisateur()).stream()
                .filter(rapport -> rapport.estVisiblePar(contexte.identifiantUtilisateur())).toList();
    }

    @Journalise(ActeJournalise.ENREGISTRER_UN_RAPPORT_ANALYTIQUE)
    public RapportAnalytique enregistrer(ContexteAutorisation contexte, RapportAnalytique.Contenu contenu) {
        exigerLeDroitDEnregistrer(contexte, contenu);
        RapportAnalytique rapport = RapportAnalytique.nouveau(identifiants.get(), contexte.etablissement(),
                contexte.identifiantUtilisateur(), contenu, horloge.instant());
        exigerUnNomLibre(contexte, rapport.nom(), null);
        rapports.enregistrer(rapport);
        return rapport;
    }

    @Journalise(ActeJournalise.ENREGISTRER_UN_RAPPORT_ANALYTIQUE)
    public RapportAnalytique modifier(ContexteAutorisation contexte, String identifiant,
                                      RapportAnalytique.Contenu contenu) {
        exigerLeDroitDEnregistrer(contexte, contenu);
        RapportAnalytique courant = sien(contexte, identifiant);
        RapportAnalytique modifie = courant.modifier(contexte.identifiantUtilisateur(), contenu, horloge.instant());
        exigerUnNomLibre(contexte, modifie.nom(), courant.identifiant());
        rapports.enregistrer(modifie);
        return modifie;
    }

    @Journalise(ActeJournalise.ENREGISTRER_UN_RAPPORT_ANALYTIQUE)
    public void supprimer(ContexteAutorisation contexte, String identifiant) {
        exigerLeConstructeur(contexte);
        rapports.supprimer(contexte.etablissement(), sien(contexte, identifiant).identifiant());
    }

    private void exigerLeConstructeur(ContexteAutorisation contexte) {
        contexte.exigerPermission(ConstruireDesRapportsAnalytiques.PERMISSION, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_EXTRACTION);
        activations.de(contexte.etablissement()).exigerLeConstructeur();
    }

    private void exigerLeDroitDEnregistrer(ContexteAutorisation contexte, RapportAnalytique.Contenu contenu) {
        exigerLeConstructeur(contexte);
        if (contenu.partage() == PorteeDuPartage.ETABLISSEMENT) {
            contexte.exigerPermission("rapports.vues.partager", Role.ROLE_TS_PILOTAGE);
        }
    }

    private RapportAnalytique sien(ContexteAutorisation contexte, String identifiant) {
        RapportAnalytique rapport = rapports.rapport(contexte.etablissement(), cle(identifiant))
                .filter(trouve -> trouve.estVisiblePar(contexte.identifiantUtilisateur()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.analytique.rapport-introuvable",
                        "Rapport introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        if (!rapport.appartientA(contexte.identifiantUtilisateur())) {
            throw new AccesRefuse("refus.application.analytique.seule-personne-qui-enregistre-rapport-modifie-supprime",
                    "Seule la personne qui a enregistré ce rapport le modifie ou le supprime.");
        }
        return rapport;
    }

    private void exigerUnNomLibre(ContexteAutorisation contexte, String nom, UUID sauf) {
        if (rapports.nomPris(contexte.etablissement(), contexte.identifiantUtilisateur(), nom, sauf)) {
            throw new RegleMetierViolee("refus.application.analytique.vous-avez-deja-rapport-nomme",
                    "Vous avez déjà un rapport nommé « {{nom}} ».",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
    }

    private static UUID cle(String identifiant) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException | NullPointerException malForme) {
            throw new RessourceIntrouvable("refus.application.analytique.rapport-introuvable",
                    "Rapport introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
    }
}
