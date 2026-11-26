package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueCompetence;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueCompetences;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.UUID;

/**
 * Les compétences et qualifications reconnues aux intervenants (critère 5.3 du Devis, ADR-0040), tirées du
 * référentiel « competence » que l'établissement administre. Seul qui gère la planification les reconnaît
 * ou les retire, dans sa portée : c'est sur elles que l'assignation contrôle une compétence manquante.
 */
public class GererLesCompetences {

    private final AccesALaPlanification acces;

    public GererLesCompetences(SourcesDeLaPlanification sources) {
        this.acces = new AccesALaPlanification(sources);
    }

    @Journalise(ActeJournalise.CONSULTER_LES_COMPETENCES)
    public VueCompetences competencesDe(ContexteAutorisation contexte, String intervenant) {
        AccesALaPlanification.exigerLaGestionDesCompetences(contexte);
        String vise = acces.intervenantCouvert(contexte, intervenant, AccesALaPlanification.COMPETENCES);
        return vue(contexte, vise);
    }

    @Journalise(ActeJournalise.GERER_LES_COMPETENCES)
    public VueCompetences attribuer(ContexteAutorisation contexte, String intervenant, UUID competence) {
        AccesALaPlanification.exigerLaGestionDesCompetences(contexte);
        String vise = acces.intervenantCouvert(contexte, intervenant, AccesALaPlanification.COMPETENCES);
        ValeurDeReferentiel valeur = acces.sources().referentiels().exigerActive(contexte.etablissement(),
                ReferentielsDeLaPlanification.COMPETENCE, competence);
        acces.sources().competences().attribuer(new CompetenceDIntervenant(contexte.etablissement(), vise,
                valeur.id(), contexte.identifiantUtilisateur(), acces.horloge(contexte).instant()));
        return vue(contexte, vise);
    }

    @Journalise(ActeJournalise.GERER_LES_COMPETENCES)
    public VueCompetences retirer(ContexteAutorisation contexte, String intervenant, String competence) {
        AccesALaPlanification.exigerLaGestionDesCompetences(contexte);
        String vise = acces.intervenantCouvert(contexte, intervenant, AccesALaPlanification.COMPETENCES);
        IdentifiantValeur retiree = new IdentifiantValeur(AccesALaPlanification.cle(competence, "Compétence"));
        if (!acces.sources().competences().retirer(contexte, vise, retiree)) {
            throw new RessourceIntrouvable("refus.application.planification.intervenant-detient-competence",
                    "Cet intervenant ne détient pas cette compétence.");
        }
        return vue(contexte, vise);
    }

    private VueCompetences vue(ContexteAutorisation contexte, String intervenant) {
        Referentiel competences = acces.sources().referentiels().referentiel(contexte.etablissement(),
                ReferentielsDeLaPlanification.COMPETENCE);
        return new VueCompetences(intervenant, acces.sources().competences().de(contexte, intervenant).stream()
                .map(detenue -> {
                    ValeurDeReferentiel valeur = competences.valeur(detenue.competence());
                    return new VueCompetence(detenue.competence().valeur().toString(), valeur.code(),
                            valeur.libelles().francais(), detenue.attribueePar(), detenue.attribueeA().toString());
                }).toList());
    }
}
