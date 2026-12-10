package ca.vinaitsolution.telesoin.application.dictionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.dictionnaire.GererLeDictionnaireDesInterventions.SaisieDeCorrespondance;
import ca.vinaitsolution.telesoin.application.dictionnaire.GererLeDictionnaireDesInterventions.SaisieDeDefinition;
import ca.vinaitsolution.telesoin.application.dictionnaire.GererLeDictionnaireDesInterventions.Valeur;
import ca.vinaitsolution.telesoin.application.dictionnaire.GererLeDictionnaireDesInterventions.VueFiche;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.domain.dictionnaire.DepotDictionnaire;
import ca.vinaitsolution.telesoin.domain.dictionnaire.EntreeDuDictionnaire;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 11.4 du Devis (ADR-0034) : le dictionnaire documente les valeurs des référentiels existants sans
 * les recopier, sous la permission d'administrer, et garde ses correspondances datées.
 */
@DisplayName("Dictionnaire des interventions et des services (critère 11.4)")
class GererLeDictionnaireDesInterventionsTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("CISSS-GASPESIE");
    private static final Instant MAINTENANT = Instant.parse("2026-11-19T15:00:00Z");
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 19);
    private static final CalendrierDesEtablissements CALENDRIER = etablissement -> Clock.fixed(MAINTENANT,
            ZoneOffset.UTC);
    private static final String TYPE = NoteIntervention.REFERENTIEL_DU_TYPE;

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final DictionnaireEnMemoire depot = new DictionnaireEnMemoire();
    private GererLeDictionnaireDesInterventions dictionnaire;
    private UUID appel;
    private UUID heure;
    private UUID iClsc;

    @BeforeEach
    void preparer() {
        AtomicLong compteur = new AtomicLong();
        dictionnaire = new GererLeDictionnaireDesInterventions(depot, referentiels.consultation(), CALENDRIER,
                () -> new UUID(0xC, compteur.incrementAndGet()));
        appel = referentiels.typeDIntervention(ICI, "APPEL_TELEPHONIQUE");
        heure = referentiels.valeur(ICI, EntreeDuDictionnaire.REFERENTIEL_DES_UNITES, "HEURE");
        iClsc = referentiels.valeur(ICI, EntreeDuDictionnaire.REFERENTIEL_DES_NOMENCLATURES, "I_CLSC");
    }

    private static ContexteAutorisation en(String... permissions) {
        return new ContexteAutorisation("admin", ICI, Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION), Set.of(permissions));
    }

    private static ContexteAutorisation administration() {
        return en("referentiel.dictionnaire.consulter", "referentiel.dictionnaire.administrer");
    }

    private VueFiche fiche(UUID valeur) {
        return dictionnaire.consulter(administration()).stream().filter(f -> f.valeur().equals(valeur.toString()))
                .findFirst().orElseThrow();
    }

    @Test
    @DisplayName("montre chaque valeur des référentiels offerts, documentée ou non, telle que son référentiel la tient")
    void consultation() {
        List<VueFiche> fiches = dictionnaire.consulter(en("referentiel.dictionnaire.consulter"));

        assertThat(fiches).extracting(VueFiche::code).containsExactly("APPEL_TELEPHONIQUE", "ENSEIGNEMENT");
        assertThat(fiches).allSatisfy(fiche -> {
            assertThat(fiche.type()).isEqualTo(TYPE);
            assertThat(fiche.definition()).isNull();
            assertThat(fiche.unite()).isNull();
            assertThat(fiche.correspondances()).isEmpty();
            assertThat(fiche.active()).isTrue();
        });
        assertThat(fiches.get(0).libelle()).isEqualTo("Appel téléphonique");
    }

    @Test
    @DisplayName("documente une valeur : définition, unité, durée normée, validité; la redéfinir garde ses correspondances")
    void definir() {
        dictionnaire.definir(administration(), new Valeur(TYPE, appel),
                new SaisieDeDefinition("Appel planifié avec l'usager.", heure, 15, null, null));
        dictionnaire.ajouterUneCorrespondance(administration(), new Valeur(TYPE, appel),
                new SaisieDeCorrespondance(iClsc, "A-01", "Appel", null, null));

        VueFiche fiche = fiche(appel);
        assertThat(fiche.definition()).isEqualTo("Appel planifié avec l'usager.");
        assertThat(fiche.unite().code()).isEqualTo("HEURE");
        assertThat(fiche.dureeNormeeMinutes()).isEqualTo(15);
        assertThat(fiche.valideDu()).isEqualTo(AUJOURDHUI);
        assertThat(fiche.valideAu()).isNull();

        dictionnaire.definir(administration(), new Valeur(TYPE, appel), new SaisieDeDefinition("Redéfini.", null, null,
                LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1)));

        VueFiche redefinie = fiche(appel);
        assertThat(redefinie.definition()).isEqualTo("Redéfini.");
        assertThat(redefinie.unite()).isNull();
        assertThat(redefinie.valideAu()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(redefinie.correspondances()).singleElement().satisfies(c -> {
            assertThat(c.code()).isEqualTo("A-01");
            assertThat(c.nomenclature().libelle()).isEqualTo("I-CLSC");
            assertThat(c.enVigueur()).isTrue();
        });
    }

    @Test
    @DisplayName("une correspondance se ferme à une date, aujourd'hui par défaut, et reste lisible")
    void correspondances() {
        Valeur valeur = new Valeur(TYPE, appel);
        dictionnaire.definir(administration(), valeur, new SaisieDeDefinition("D", null, null, null, null));
        dictionnaire.ajouterUneCorrespondance(administration(), valeur,
                new SaisieDeCorrespondance(iClsc, "A-01", null, LocalDate.of(2026, 1, 1), null));
        String identifiant = fiche(appel).correspondances().get(0).identifiant();

        assertThatThrownBy(() -> dictionnaire.ajouterUneCorrespondance(administration(), valeur,
                new SaisieDeCorrespondance(iClsc, "A-02", null, null, null))).isInstanceOf(RegleMetierViolee.class);

        dictionnaire.fermerUneCorrespondance(administration(), valeur, identifiant, null);
        dictionnaire.ajouterUneCorrespondance(administration(), valeur,
                new SaisieDeCorrespondance(iClsc, "A-02", null, null, null));

        assertThat(fiche(appel).correspondances()).extracting(c -> c.code() + ":" + c.enVigueur())
                .containsExactly("A-01:false", "A-02:true");
        assertThatThrownBy(() -> dictionnaire.fermerUneCorrespondance(administration(), valeur, "inconnue",
                AUJOURDHUI)).isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> dictionnaire.fermerUneCorrespondance(administration(), valeur, identifiant,
                LocalDate.of(2026, 12, 1))).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("un code saisi par erreur se retire le jour même : le bon le remplace aussitôt, l'erroné reste lisible")
    void retraitLeJourMeme() {
        Valeur valeur = new Valeur(TYPE, appel);
        dictionnaire.definir(administration(), valeur, new SaisieDeDefinition("D", null, null, null, null));
        dictionnaire.ajouterUneCorrespondance(administration(), valeur,
                new SaisieDeCorrespondance(iClsc, "A-0I", null, null, null));
        String erronee = fiche(appel).correspondances().get(0).identifiant();

        dictionnaire.retirerUneCorrespondance(administration(), valeur, erronee);
        dictionnaire.ajouterUneCorrespondance(administration(), valeur,
                new SaisieDeCorrespondance(iClsc, "A-01", null, null, null));

        assertThat(fiche(appel).correspondances())
                .extracting(c -> c.code() + ":" + c.enVigueur() + ":" + c.retiree())
                .containsExactlyInAnyOrder("A-0I:false:true", "A-01:true:false");
        assertThatThrownBy(() -> dictionnaire.retirerUneCorrespondance(administration(), valeur, erronee))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> dictionnaire.retirerUneCorrespondance(administration(), valeur, "inconnue"))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("une correspondance qui a déjà valu ne se retire pas : elle se ferme")
    void retraitApresUsage() {
        Valeur valeur = new Valeur(TYPE, appel);
        dictionnaire.definir(administration(), valeur, new SaisieDeDefinition("D", null, null, null, null));
        dictionnaire.ajouterUneCorrespondance(administration(), valeur,
                new SaisieDeCorrespondance(iClsc, "A-01", null, LocalDate.of(2026, 1, 1), null));
        String ancienne = fiche(appel).correspondances().get(0).identifiant();

        assertThatThrownBy(() -> dictionnaire.retirerUneCorrespondance(administration(), valeur, ancienne))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("fermez-le plutôt");
    }

    @Test
    @DisplayName("une correspondance ne vient qu'après la définition, et vers une nomenclature active")
    void prealables() {
        Valeur valeur = new Valeur(TYPE, appel);
        assertThatThrownBy(() -> dictionnaire.ajouterUneCorrespondance(administration(), valeur,
                new SaisieDeCorrespondance(iClsc, "A", null, null, null))).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("Définissez");
        dictionnaire.definir(administration(), valeur, new SaisieDeDefinition("D", null, null, null, null));
        assertThatThrownBy(() -> dictionnaire.ajouterUneCorrespondance(administration(), valeur,
                new SaisieDeCorrespondance(UUID.randomUUID(), "A", null, null, null)))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> dictionnaire.definir(administration(), valeur,
                new SaisieDeDefinition("D", iClsc, null, null, null))).isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("ne documente que les valeurs existantes des deux référentiels offerts")
    void valeursDocumentables() {
        SaisieDeDefinition saisie = new SaisieDeDefinition("D", null, null, null, null);

        assertThatThrownBy(() -> dictionnaire.definir(administration(), new Valeur("programme", appel), saisie))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> dictionnaire.definir(administration(), new Valeur(null, appel), saisie))
                .isInstanceOf(RegleMetierViolee.class);
        // Le module des services offerts n'est pas actif dans ce double : sa liste n'est pas documentable ici.
        assertThatThrownBy(() -> dictionnaire.definir(administration(), new Valeur("service-offert", appel), saisie))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> dictionnaire.definir(administration(), new Valeur(TYPE, null), saisie))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> dictionnaire.definir(administration(), new Valeur(TYPE, UUID.randomUUID()), saisie))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("consulter exige la consultation; modifier, l'administration du dictionnaire")
    void permissions() {
        Valeur valeur = new Valeur(TYPE, appel);
        ContexteAutorisation lecteur = en("referentiel.dictionnaire.consulter");

        assertThatThrownBy(() -> dictionnaire.consulter(en())).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> dictionnaire.definir(lecteur, valeur, new SaisieDeDefinition("D", null, null, null,
                null))).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> dictionnaire.ajouterUneCorrespondance(lecteur, valeur,
                new SaisieDeCorrespondance(iClsc, "A", null, null, null))).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> dictionnaire.retirerUneCorrespondance(lecteur, valeur, "x"))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> dictionnaire.fermerUneCorrespondance(lecteur, valeur, "x", null))
                .isInstanceOf(AccesRefuse.class);
        assertThat(depot.fiches).isEmpty();
    }

    @Test
    @DisplayName("une unité ou une nomenclature retirée du référentiel se lit encore, nommée comme telle")
    void valeurRetiree() {
        Valeur valeur = new Valeur(TYPE, appel);
        dictionnaire.definir(administration(), valeur, new SaisieDeDefinition("D", heure, null, null, null));
        EntreeDuDictionnaire entree = depot.fiches.values().iterator().next();
        depot.enregistrer(entree.definir(new EntreeDuDictionnaire.Definition("D",
                new IdentifiantValeur(UUID.randomUUID()), null, entree.definition().validite()), "admin", MAINTENANT));

        assertThat(fiche(appel).unite().libelle()).isEqualTo("Valeur retirée");
    }

    private static final class DictionnaireEnMemoire implements DepotDictionnaire {

        private final Map<IdentifiantValeur, EntreeDuDictionnaire> fiches = new LinkedHashMap<>();

        @Override
        public List<EntreeDuDictionnaire> entrees(IdentifiantEtablissement etablissement) {
            return fiches.values().stream().filter(fiche -> fiche.etablissement().equals(etablissement)).toList();
        }

        @Override
        public Optional<EntreeDuDictionnaire> entree(IdentifiantEtablissement etablissement, IdentifiantValeur valeur) {
            return Optional.ofNullable(fiches.get(valeur)).filter(fiche -> fiche.etablissement().equals(etablissement));
        }

        @Override
        public void enregistrer(EntreeDuDictionnaire entree) {
            fiches.put(entree.valeur(), entree);
        }
    }
}
