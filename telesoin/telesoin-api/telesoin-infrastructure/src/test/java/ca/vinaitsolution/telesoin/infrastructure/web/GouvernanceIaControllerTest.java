package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.plateforme.ChoisirLeMoteurIa;
import ca.vinaitsolution.telesoin.application.plateforme.MoteursDIa;
import ca.vinaitsolution.telesoin.application.plateforme.PerimetreDeLIa;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDeMoteurIa;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DecisionDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.LieuDeTraitement;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import ca.vinaitsolution.telesoin.domain.plateforme.RegistreDesAutorisationsIa;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Ce que les essais sur PostgreSQL ne savent pas provoquer : la plateforme d'essai n'offre que les règles
 * locales, si bien qu'aucun choix n'y aboutit. Ici, deux moteurs sont offerts et le choix est inscrit
 * (ADR-0027).
 */
@DisplayName("Gouvernance de l'IA — choix du moteur abouti")
class GouvernanceIaControllerTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");

    @Test
    @DisplayName("un retour aux règles locales est inscrit et rendu, daté et signé")
    void choixAbouti() {
        List<ChoixDeMoteurIa> inscrits = new ArrayList<>();
        DepotChoixDesMoteursIa choix = new DepotChoixDesMoteursIa() {
            @Override
            public ChoixDesMoteursIa de(IdentifiantEtablissement etablissement) {
                return new ChoixDesMoteursIa(etablissement, inscrits);
            }

            @Override
            public void ajouter(IdentifiantEtablissement etablissement, ChoixDeMoteurIa ligne) {
                inscrits.add(ligne);
            }
        };
        DepotAutorisationsIa registreVide = new DepotAutorisationsIa() {
            @Override
            public RegistreDesAutorisationsIa de(IdentifiantEtablissement etablissement) {
                return RegistreDesAutorisationsIa.vide(etablissement);
            }

            @Override
            public void inscrire(IdentifiantEtablissement etablissement, AutorisationIa autorisation) {
                throw new UnsupportedOperationException();
            }

            @Override
            public void ajouterDecision(UUID autorisation, DecisionDeLOrganisme decision) {
                throw new UnsupportedOperationException();
            }
        };
        Clock horloge = Clock.fixed(Instant.parse("2027-03-16T15:00:00Z"), ZoneOffset.UTC);
        MoteurDIa regles = new MoteurDIa("interpretation-local", "Règles locales", "plateforme",
                LieuDeTraitement.dansLaPlateforme(), false, false);
        MoteurDIa modele = new MoteurDIa("interpretation-essai", "Modèle d'essai", "Fournisseur d'essai (fictif)",
                new LieuDeTraitement("CA", "Région d'essai (fictive)"), true, true);
        MoteursDIa<MoteurDIa> moteurs = new MoteursDIa<>("interpretation", List.of(
                new MoteursDIa.Offert<>(regles, Function.identity()),
                new MoteursDIa.Offert<>(modele, Function.identity())), choix, registreVide, vise -> horloge);
        PerimetreDeLIa perimetre = new PerimetreDeLIa(CatalogueDesModules.constituer(List.of(
                DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme"), true))),
                List.of(new PerimetreDeLIa.DeclarationDeSysteme("interpretation", new CleDeModule("plateforme"),
                        moteurs)), cle -> Optional.of(cle));
        ContexteAutorisation administration = new ContexteAutorisation("admin.gim", GIM, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
        FournisseurContexte fournisseur = new FournisseurContexte(null) {
            @Override
            public ContexteAutorisation depuis(HttpServletRequest requete) {
                return administration;
            }
        };
        GouvernanceIaController controleur = new GouvernanceIaController(null, null,
                new ChoisirLeMoteurIa(perimetre, choix, registreVide, vise -> horloge), null, fournisseur);

        PerimetreDeLIa.VueChoixDeMoteurIa vue = controleur.choisirLeMoteur(null, "interpretation",
                new ChoisirLeMoteurIa.DemandeDeChoix("interpretation-local", null, "Retour aux règles locales"));

        assertThat(vue.moteur()).isEqualTo("interpretation-local");
        assertThat(vue.saisiPar()).isEqualTo("admin.gim");
        assertThat(vue.saisiA()).isEqualTo(horloge.instant());
        assertThat(inscrits).hasSize(1);
    }
}
