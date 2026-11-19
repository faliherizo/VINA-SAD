package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueDemande;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueEquipe;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueEvenement;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueJalons;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueTransition;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.JalonsDeLaDemande;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Rédige les vues d'une requête : les référentiels, les noms des usagers, les libellés des équipes et
 * les versions de cycle sont lus une fois pour toute la page, non une fois par ligne.
 */
final class RedactionDesVues {

    private final AccesAuxDemandes acces;
    private final ContexteAutorisation contexte;
    private final ValeursDesDemandes valeurs;
    private final Instant maintenant;
    private final Map<IdentifiantUsager, String> noms = new HashMap<>();
    private final Map<IdentifiantEquipe, String> equipes = new HashMap<>();
    private final Map<Integer, DefinitionDeCycleDeVie> cycles = new HashMap<>();

    RedactionDesVues(AccesAuxDemandes acces, ContexteAutorisation contexte) {
        this.acces = acces;
        this.contexte = contexte;
        this.valeurs = ValeursDesDemandes.charger(acces.sources().referentiels(), contexte.etablissement());
        this.maintenant = acces.maintenant(contexte);
    }

    ValeursDesDemandes valeurs() {
        return valeurs;
    }

    Instant maintenant() {
        return maintenant;
    }

    /** Nomme ces usagers en une seule interrogation du registre. */
    RedactionDesVues nommer(Collection<IdentifiantUsager> usagers) {
        Set<IdentifiantUsager> inconnus = usagers.stream().filter(usager -> !noms.containsKey(usager))
                .collect(Collectors.toSet());
        if (!inconnus.isEmpty()) {
            acces.sources().usagers().parIdentifiants(contexte, inconnus)
                    .forEach(usager -> noms.put(usager.identifiant(), usager.nomAffichage()));
        }
        return this;
    }

    String nomDe(IdentifiantUsager usager) {
        nommer(List.of(usager));
        // « Personne suivie » plutôt qu'un identifiant : un écran ne montre jamais un UUID.
        return noms.getOrDefault(usager, "Personne suivie");
    }

    VueEquipe equipe(IdentifiantEquipe equipe) {
        String libelle = equipes.computeIfAbsent(equipe, cle -> acces.sources().organisation().equipe(contexte, cle)
                .map(Equipe::libelle).orElse("Équipe retirée"));
        return new VueEquipe(equipe.valeur().toString(), libelle);
    }

    DefinitionDeCycleDeVie cycleDe(DemandeDeService demande) {
        return cycles.computeIfAbsent(demande.position().version(), version -> acces.cycleDe(demande));
    }

    VueDemande demande(DemandeDeService demande) {
        DefinitionDeCycleDeVie cycle = cycleDe(demande);
        List<VueTransition> transitions = cycle.offertes(demande.position().etat(), contexte::possedePermission)
                .stream().map(t -> new VueTransition(t.code(), t.libelle(), t.motifExige())).toList();
        DemandeDeService.Rattachements rattachements = demande.rattachements();
        return new VueDemande(demande.identifiant().toString(), demande.usager().toString(), nomDe(demande.usager()),
                valeurs.choix(rattachements.service()), valeurs.choix(rattachements.programme()).orElse(null),
                rattachements.territoire().orElse(null), valeurs.choix(rattachements.provenance()),
                valeurs.choix(demande.priorite()), valeurs.estUrgente(demande.priorite()), demande.objet(),
                demande.elementsManquants().orElse(null), demande.recueA(), demande.echeance().orElse(null),
                demande.estEchueA(maintenant), equipe(demande.equipe()), demande.intervenant().orElse(null),
                demande.position().etat(), cycle.etat(demande.position().etat()).libelle(), demande.nature().name(),
                transitions, demande.premiereInterventionA().orElse(null));
    }

    VueEvenement evenement(EvenementDeDemande ligne, DefinitionDeCycleDeVie cycle) {
        String libelleTransition = ligne.transition() == null ? null
                : cycle.contenu().transitions().stream().filter(t -> t.code().equals(ligne.transition()))
                        .findFirst().map(t -> t.libelle()).orElse(ligne.transition());
        return new VueEvenement(ligne.nature().name(), ligne.etat(), cycle.etat(ligne.etat()).libelle(),
                ligne.transition(), libelleTransition, lisible(ligne, ligne.changement().avant()),
                lisible(ligne, ligne.changement().apres()), ligne.motif(), ligne.auteur(), ligne.survenueA(),
                ligne.imputation().consigneA());
    }

    /** Une priorité ou une équipe citée par son identifiant se lit par son libellé. */
    private String lisible(EvenementDeDemande ligne, String valeur) {
        if (valeur == null) {
            return null;
        }
        return switch (ligne.nature()) {
            case PRIORISATION -> valeurs.libelleDe(valeur);
            case ORIENTATION -> equipe(new IdentifiantEquipe(UUID.fromString(valeur))).libelle();
            default -> valeur;
        };
    }

    static VueJalons jalons(JalonsDeLaDemande jalons) {
        return new VueJalons(jalons.reception(), jalons.assignation().orElse(null),
                jalons.premiereIntervention().orElse(null), jalons.priseEnCharge().orElse(null),
                minutes(jalons, jalons.assignation()), minutes(jalons, jalons.premiereIntervention()),
                minutes(jalons, jalons.priseEnCharge()));
    }

    private static Long minutes(JalonsDeLaDemande jalons, Optional<Instant> jalon) {
        return JalonsDeLaDemande.depuisLaReception(jalons.reception(), jalon).map(Duration::toMinutes).orElse(null);
    }

    static Set<IdentifiantUsager> usagersDe(Collection<DemandeDeService> demandes) {
        return demandes.stream().map(DemandeDeService::usager).collect(Collectors.toSet());
    }
}
