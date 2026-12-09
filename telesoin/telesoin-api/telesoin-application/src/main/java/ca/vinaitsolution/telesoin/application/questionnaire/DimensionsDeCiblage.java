package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReferentielsDesFormulaires;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Les valeurs qu'une règle d'applicabilité peut nommer, par dimension (critère 4.9 du Devis; ADR-0032,
 * ADR-0056) : professions, rôles, services, programmes, territoires et contextes d'intervention de
 * l'établissement. Partagé par le ciblage des formulaires et celui des types de plan, pour qu'un même code
 * se vérifie partout de la même façon.
 *
 * <p>Chaque code nommé doit exister dans l'établissement au moment où la règle est fixée : une faute de
 * frappe produirait un outil que personne ne voit, sans erreur nulle part. Les permissions restent celles
 * de l'appelant.
 */
public final class DimensionsDeCiblage {

    private final ConsulterLesReferentiels referentiels;
    private final DepotOrganisation organisation;
    private final LibellesDesRoles libellesDesRoles;

    public DimensionsDeCiblage(ConsulterLesReferentiels referentiels, DepotOrganisation organisation,
                               LibellesDesRoles libellesDesRoles) {
        this.referentiels = referentiels;
        this.organisation = organisation;
        this.libellesDesRoles = libellesDesRoles;
    }

    /** Une valeur qu'une dimension peut nommer, avec ce que l'écran en affiche. */
    public record Option(String code, String libelle, boolean active) {
    }

    /** Les valeurs offertes, par dimension, dans l'ordre des dimensions de la règle. */
    public Map<String, List<Option>> offertes(ContexteAutorisation contexte) {
        Map<String, List<Option>> dimensions = new LinkedHashMap<>();
        dimensions.put("professions", valeurs(contexte, ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION));
        Map<String, String> libelles = libellesDesRoles.libelles(contexte.etablissement());
        // L'exploitant de la plateforme n'ouvre aucune donnée de santé : un formulaire ou un plan ciblé sur lui
        // ne s'appliquerait jamais. Il n'est donc pas offert.
        dimensions.put("roles", Arrays.stream(Role.values())
                .filter(role -> role != Role.ROLE_TS_SUPER_ADMIN)
                .map(role -> new Option(role.name(), libelles.getOrDefault(role.name(), role.name()), true))
                .toList());
        dimensions.put("services", valeurs(contexte, ReferentielsDeLOrganisation.SERVICE_OFFERT));
        dimensions.put("programmes", valeurs(contexte, ReferentielsDeLOrganisation.PROGRAMME));
        dimensions.put("territoires", organisation.territoires(contexte).stream()
                .map(territoire -> new Option(territoire.code(), territoire.libelle(), territoire.actif())).toList());
        dimensions.put("contextes", valeurs(contexte, ReferentielsDesFormulaires.CONTEXTE_D_INTERVENTION));
        return dimensions;
    }

    /** Refuse, en les nommant, les codes que l'établissement ne connaît pas. */
    public void exigerConnues(ContexteAutorisation contexte, Applicabilite applicabilite) {
        Map<String, List<Option>> offertes = offertes(contexte);
        applicabilite.dimensions().forEach((dimension, codes) -> exigerOffertes(dimension, codes, offertes));
    }

    private static void exigerOffertes(String dimension, Set<String> codes, Map<String, List<Option>> offertes) {
        List<String> connus = offertes.get(dimension).stream().map(Option::code).toList();
        List<String> inconnus = codes.stream().filter(codeNomme -> !connus.contains(codeNomme)).sorted().toList();
        if (!inconnus.isEmpty()) {
            throw new RegleMetierViolee("refus.application.questionnaire.valeur-inconnue-etablissement",
                    "Valeur(s) inconnue(s) de l'établissement pour « {{dimension}} » : {{inconnus}}.",
                    ParametreDeRefus.texte("dimension", String.valueOf(dimension)),
                    ParametreDeRefus.texte("inconnus", String.valueOf(String.join(", ", inconnus))));
        }
    }

    private List<Option> valeurs(ContexteAutorisation contexte, String type) {
        return referentiels.referentiel(contexte.etablissement(), type).valeurs().stream()
                .map(valeur -> new Option(valeur.code(), valeur.libelles().francais(), valeur.active()))
                .toList();
    }
}
