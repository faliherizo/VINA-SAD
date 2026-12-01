package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les valeurs de référentiel qu'une demande nomme — service, programme, provenance, priorité —,
 * chargées une fois par requête : une page de la file en cite des dizaines.
 *
 * <p>Désactivées comprises : ce qu'une demande a retenu reste lisible (ADR-0004). Le code ne lit de
 * la priorité que ses attributs, jamais son code.
 */
final class ValeursDesDemandes {

    private static final List<String> TYPES = List.of(ReferentielsDeLOrganisation.SERVICE_OFFERT,
            ReferentielsDeLOrganisation.PROGRAMME, ReferentielsDesDemandes.PROVENANCE, ReferentielsDesDemandes.PRIORITE);

    private final Map<IdentifiantValeur, ValeurDeReferentiel> valeurs;
    private final Set<IdentifiantValeur> urgentes;

    private ValeursDesDemandes(Map<IdentifiantValeur, ValeurDeReferentiel> valeurs, Set<IdentifiantValeur> urgentes) {
        this.valeurs = valeurs;
        this.urgentes = urgentes;
    }

    static ValeursDesDemandes charger(ConsulterLesReferentiels referentiels, IdentifiantEtablissement etablissement) {
        Map<IdentifiantValeur, ValeurDeReferentiel> valeurs = TYPES.stream()
                .flatMap(type -> referentiels.referentiel(etablissement, type).valeurs().stream())
                .collect(Collectors.toMap(ValeurDeReferentiel::id, Function.identity(), (premiere, autre) -> premiere));
        Set<IdentifiantValeur> urgentes = referentiels.referentiel(etablissement, ReferentielsDesDemandes.PRIORITE)
                .valeurs().stream().filter(valeur -> valeur.attributVrai(ReferentielsDesDemandes.URGENTE))
                .map(ValeurDeReferentiel::id).collect(Collectors.toUnmodifiableSet());
        return new ValeursDesDemandes(valeurs, urgentes);
    }

    VueChoix choix(IdentifiantValeur id) {
        return VueChoix.de(valeur(id));
    }

    Optional<VueChoix> choix(Optional<IdentifiantValeur> id) {
        return id.map(this::choix);
    }

    /** Le libellé d'une valeur citée par son identifiant écrit à l'historique; le texte tel quel sinon. */
    String libelleDe(String identifiantEcrit) {
        return valeurs.values().stream().filter(valeur -> valeur.id().valeur().toString().equals(identifiantEcrit))
                .findFirst().map(valeur -> valeur.libelles().francais()).orElse(identifiantEcrit);
    }

    boolean estUrgente(IdentifiantValeur priorite) {
        return urgentes.contains(priorite);
    }

    Set<IdentifiantValeur> urgentes() {
        return urgentes;
    }

    private ValeurDeReferentiel valeur(IdentifiantValeur id) {
        ValeurDeReferentiel valeur = valeurs.get(id);
        if (valeur == null) {
            throw new RessourceIntrouvable("refus.application.demande.valeur-referentiel-introuvable",
                    "Valeur de référentiel introuvable : {{id}}",
                    ParametreDeRefus.texte("id", String.valueOf(id.valeur())));
        }
        return valeur;
    }
}
