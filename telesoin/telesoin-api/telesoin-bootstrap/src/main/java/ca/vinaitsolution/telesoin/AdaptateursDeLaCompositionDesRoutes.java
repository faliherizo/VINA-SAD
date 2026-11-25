package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.route.CategoriesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.route.CompositionDesRoutes;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * La composition des routes (critère 6.1, ADR-0119) branchée sur l'existant : la profession au profil de chacun, la
 * qualité de prestataire externe au rôle de son compte, les deux règles aux paramètres du module « planification », et
 * les professions d'un service à l'attribut {@value #ATTRIBUT_PROFESSIONS} du référentiel des services offerts.
 */
final class AdaptateursDeLaCompositionDesRoutes {

    static final String MODULE = "planification";
    static final String PAR_PROFESSION = "routesParProfession";
    static final String SANS_PRESTATAIRES_EXTERNES = "routesSansPrestatairesExternes";
    /** Codes des professions qui rendent le service, séparés par des virgules; vide : toutes. */
    static final String ATTRIBUT_PROFESSIONS = "professions";

    private AdaptateursDeLaCompositionDesRoutes() {
    }

    static CategoriesDesIntervenants categories(DepotProfils profils, DepotComptes comptes) {
        return (contexte, intervenants) -> {
            Map<String, ProfilUtilisateur> parPersonne = profils.parIdentifiants(intervenants, contexte.etablissement())
                    .stream().collect(Collectors.toMap(ProfilUtilisateur::identifiantUtilisateur, Function.identity(),
                            (un, autre) -> un));
            Set<String> externes = comptes.deLEtablissement(contexte, contexte.etablissement()).stream()
                    .filter(compte -> compte.roles().contains(Role.ROLE_TS_PARTENAIRE))
                    .flatMap(compte -> java.util.stream.Stream.of(compte.identifiant(), compte.identifiantMetier()))
                    .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
            Map<String, CompositionDesRoutes.Categorie> categories = new HashMap<>();
            intervenants.forEach(intervenant -> categories.put(intervenant, new CompositionDesRoutes.Categorie(
                    Optional.ofNullable(parPersonne.get(intervenant)).flatMap(ProfilUtilisateur::profession),
                    externes.contains(intervenant))));
            return categories;
        };
    }

    static Function<ContexteAutorisation, CompositionDesRoutes> regles(ParametresDEtablissement parametres,
                                                                       ConsulterLesReferentiels referentiels) {
        return contexte -> {
            ConfigurationDeModule configuration = parametres.enVigueur(contexte.etablissement(), MODULE);
            boolean parProfession = vrai(configuration, PAR_PROFESSION);
            boolean sansExternes = vrai(configuration, SANS_PRESTATAIRES_EXTERNES);
            if (!parProfession) {
                return new CompositionDesRoutes(false, sansExternes, Map.of());
            }
            Referentiel professions = referentiels.referentiel(contexte.etablissement(),
                    ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION);
            Map<IdentifiantValeur, Set<IdentifiantValeur>> parService = new HashMap<>();
            for (ValeurDeReferentiel service : referentiels.referentiel(contexte.etablissement(),
                    ReferentielsDeLOrganisation.SERVICE_OFFERT).valeurs()) {
                Set<IdentifiantValeur> reservees = service.attribut(ATTRIBUT_PROFESSIONS).stream()
                        .flatMap(codes -> Arrays.stream(codes.split(","))).map(String::strip)
                        .flatMap(code -> professions.parCode(code).stream()).map(ValeurDeReferentiel::id)
                        .collect(Collectors.toSet());
                if (!reservees.isEmpty()) {
                    parService.put(service.id(), reservees);
                }
            }
            return new CompositionDesRoutes(true, sansExternes, parService);
        };
    }

    private static boolean vrai(ConfigurationDeModule configuration, String cle) {
        return configuration.valeur(cle).map(Boolean::parseBoolean).orElse(false);
    }
}
