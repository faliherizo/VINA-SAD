package ca.vinaitsolution.telesoin.domain.bdd.dictionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.dictionnaire.Correspondance;
import ca.vinaitsolution.telesoin.domain.dictionnaire.EntreeDuDictionnaire;
import ca.vinaitsolution.telesoin.domain.dictionnaire.EntreeDuDictionnaire.Definition;
import ca.vinaitsolution.telesoin.domain.dictionnaire.PeriodeDeValidite;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Étapes de « Dictionnaire des interventions et des services » (US-413, CE-01 à CE-10). Les identifiants des valeurs et
 * des nomenclatures sont tirés de leur nom, pour qu'un même nom désigne toujours la même valeur d'un scénario à l'autre.
 */
public class EtapesDuDictionnaireDesInterventions {

    private static final IdentifiantEtablissement ETABLISSEMENT = IdentifiantEtablissement.capitaleNationale();
    private static final String SERVICE_OFFERT = "service-offert";
    private static final String AUTEUR = "admin.capitale";
    private static final Instant MAINTENANT = Instant.parse("2026-11-28T15:00:00Z");

    private final Map<String, UUID> correspondances = new HashMap<>();
    private EntreeDuDictionnaire fiche;
    private Throwable refus;

    @Quand("on documente le service offert {string} de la définition {string}")
    public void documenterSansDuree(String service, String definition) {
        documenter(SERVICE_OFFERT, service, () -> new Definition(definition, null, null, depuis("2026-01-01")));
    }

    @Quand("on documente le service offert {string} de la définition {string}, {int} minutes, depuis le {string}")
    public void documenter(String service, String definition, int minutes, String du) {
        documenter(SERVICE_OFFERT, service, () -> new Definition(definition, null, minutes, depuis(du)));
    }

    @Quand("on documente une valeur du référentiel {string}")
    public void documenterUnAutreReferentiel(String type) {
        documenter(type, "Santé mentale", () -> new Definition("Programme-service", null, null, depuis("2026-01-01")));
    }

    @Etantdonné("le service offert {string} documenté depuis le {string}")
    public void documente(String service, String du) {
        documenter(service, "Soins infirmiers à domicile", 45, du);
        assertThat(refus).isNull();
    }

    @Etantdonné("la correspondance {string} de la nomenclature {string} depuis le {string}")
    @Quand("on ajoute la correspondance {string} de la nomenclature {string} depuis le {string}")
    public void ajouter(String code, String nomenclature, String du) {
        UUID identifiant = UUID.nameUUIDFromBytes(("correspondance:" + code).getBytes());
        agir(() -> fiche.ajouter(new Correspondance(identifiant, valeur(nomenclature), code, null, depuis(du), AUTEUR,
                MAINTENANT)));
        correspondances.put(code, identifiant);
    }

    @Etantdonné("la correspondance {string} fermée le {string}")
    @Quand("on ferme la correspondance {string} le {string}")
    public void fermer(String code, String le) {
        agir(() -> fiche.fermer(correspondances.get(code), LocalDate.parse(le), AUTEUR, MAINTENANT));
    }

    @Quand("on retire la correspondance {string} le {string}")
    public void retirer(String code, String le) {
        agir(() -> fiche.retirer(correspondances.get(code), LocalDate.parse(le), AUTEUR, MAINTENANT));
    }

    @Alors("la correspondance {string} reste à la fiche, retirée")
    public void resteRetiree(String code) {
        assertThat(fiche.correspondances()).filteredOn(c -> c.code().equals(code)).singleElement()
                .satisfies(c -> assertThat(c.estRetiree()).isTrue());
    }

    @Quand("on redéfinit la fiche : {string}")
    public void redefinir(String definition) {
        agir(() -> fiche.definir(new Definition(definition, null, null, depuis("2026-01-01")), AUTEUR, MAINTENANT));
    }

    @Alors("la fiche est refusée : {string}")
    public void refusee(String raison) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(raison);
    }

    @Alors("la fiche dit {string}, {int} minutes normées")
    public void dit(String definition, int minutes) {
        dit(definition);
        assertThat(fiche.definition().dureeNormeeMinutes()).isEqualTo(minutes);
    }

    @Alors("la fiche dit {string}")
    public void dit(String definition) {
        assertThat(refus).isNull();
        assertThat(fiche.definition().texte()).isEqualTo(definition);
    }

    @Alors("elle n'a aucune correspondance")
    public void aucuneCorrespondance() {
        assertThat(fiche.correspondances()).isEmpty();
    }

    @Alors("les codes en vigueur le {string} sont {string}")
    public void enVigueur(String jour, String codes) {
        assertThat(refus).isNull();
        assertThat(fiche.enVigueurLe(LocalDate.parse(jour))).extracting(Correspondance::code)
                .containsExactly(codes.split(", "));
    }

    private void documenter(String type, String valeur, Supplier<Definition> definition) {
        refus = catchThrowable(() -> fiche = EntreeDuDictionnaire.nouvelle(UUID.nameUUIDFromBytes(valeur.getBytes()),
                ETABLISSEMENT, type, valeur(valeur), definition.get(), AUTEUR, MAINTENANT));
    }

    private void agir(Supplier<EntreeDuDictionnaire> geste) {
        refus = catchThrowable(() -> fiche = geste.get());
    }

    private static IdentifiantValeur valeur(String nom) {
        return new IdentifiantValeur(UUID.nameUUIDFromBytes(("valeur:" + nom).getBytes()));
    }

    private static PeriodeDeValidite depuis(String du) {
        return PeriodeDeValidite.depuis(LocalDate.parse(du));
    }
}
