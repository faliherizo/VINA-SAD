package ca.vinaitsolution.telesoin.application.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SignatureElectroniqueDEssai;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.signature.FournisseursDeSignatureElectronique.AutoriteDHorodatage;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.signature.DocumentAHorodater;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.ExigenceDHorodatage;
import ca.vinaitsolution.telesoin.domain.signature.HorodatageNonOffert;
import ca.vinaitsolution.telesoin.domain.signature.OffreDesVoiesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VerificationDuSceau;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("US-653 — l'horodatage exigé de chaque document signé (ADR-0273)")
class HorodatageDesDocumentsApplicationTest {

    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-01-15T15:00:00Z"), ZoneId.of("America/Toronto"));
    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final EmpreinteDuContenu EMPREINTE = EmpreinteDuContenu.de("nature=version-de-plan\n");
    private static final String INTERNE = SignatureAuthentifieeInterne.FOURNISSEUR;
    private static final String TIERS = SignatureElectroniqueDEssai.FOURNISSEUR;

    private final SignatureElectroniqueDEssai autorite = new SignatureElectroniqueDEssai(HORLOGE);

    private SceauElectronique sceller(ExigenceDHorodatage exigence,
                                      Optional<ServiceDeSignatureElectronique> autoriteOfferte) {
        return new FournisseursDeSignatureElectronique(List.of(new SignatureAuthentifieeInterne(HORLOGE)),
                etablissement -> INTERNE, new AutoriteDHorodatage((etablissement, document) -> exigence, autoriteOfferte))
                .sceller(GIM, DocumentAHorodater.VERSION_DE_PLAN, EMPREINTE);
    }

    @Test
    @DisplayName("signature seule : l'autorité n'est pas sollicitée, même offerte")
    void signatureSeule() {
        SceauElectronique sceau = sceller(ExigenceDHorodatage.NON_REQUIS, Optional.of(autorite));
        assertThat(sceau.fournisseur()).isEqualTo(INTERNE);
        assertThat(sceau.horodate()).isFalse();
    }

    @Test
    @DisplayName("horodatage recherché ou exigé : l'autorité scelle quand elle répond, et vérifie ensuite son sceau")
    void horodate() {
        for (ExigenceDHorodatage exigence : List.of(ExigenceDHorodatage.SI_OFFERT, ExigenceDHorodatage.REQUIS)) {
            SceauElectronique sceau = sceller(exigence, Optional.of(autorite));
            assertThat(sceau.fournisseur()).isEqualTo(TIERS);
            assertThat(sceau.horodate()).isTrue();
        }
        FournisseursDeSignatureElectronique registre = new FournisseursDeSignatureElectronique(
                List.of(new SignatureAuthentifieeInterne(HORLOGE)), etablissement -> INTERNE,
                new AutoriteDHorodatage(ExigencesDHorodatage.recommandees(), Optional.of(autorite)));
        assertThat(registre.de(TIERS)).isSameAs(autorite);
    }

    @Test
    @DisplayName("autorité absente : la signature suffit si l'horodatage est facultatif, refus nommant le paramètre sinon")
    void autoriteAbsente() {
        assertThat(sceller(ExigenceDHorodatage.SI_OFFERT, Optional.empty()).fournisseur()).isEqualTo(INTERNE);
        assertThatThrownBy(() -> sceller(ExigenceDHorodatage.REQUIS, Optional.empty()))
                .isInstanceOf(HorodatageNonOffert.class).hasMessageContaining("horodatageVersionDePlan");
    }

    @Test
    @DisplayName("autorité en panne : le document se signe si l'horodatage est facultatif, rien n'est signé sinon")
    void autoriteEnPanne() {
        autorite.rendreIndisponible();
        SceauElectronique sceau = sceller(ExigenceDHorodatage.SI_OFFERT, Optional.of(autorite));
        assertThat(sceau.fournisseur()).isEqualTo(INTERNE);
        assertThat(sceau.horodate()).as("le sceau ne prétend pas à un horodatage").isFalse();
        assertThatThrownBy(() -> sceller(ExigenceDHorodatage.REQUIS, Optional.of(autorite)))
                .isInstanceOf(SignatureElectroniqueIndisponible.class);
    }

    @Test
    @DisplayName("le fournisseur retenu qui horodate déjà scelle seul; un sceau non horodaté est refusé s'il est exigé")
    void fournisseurQuiHorodate() {
        for (boolean horodate : new boolean[] {true, false}) {
            ServiceDeSignatureElectronique retenu = new FournisseurQuiPromet(horodate);
            FournisseursDeSignatureElectronique registre = new FournisseursDeSignatureElectronique(List.of(retenu),
                    etablissement -> "promet", new AutoriteDHorodatage((etablissement, document) ->
                    ExigenceDHorodatage.REQUIS, Optional.of(autorite)));
            if (horodate) {
                assertThat(registre.sceller(GIM, DocumentAHorodater.VERSION_DE_PLAN, EMPREINTE).fournisseur())
                        .isEqualTo("promet");
            } else {
                assertThatThrownBy(() -> registre.sceller(GIM, DocumentAHorodater.VERSION_DE_PLAN, EMPREINTE))
                        .isInstanceOf(SignatureElectroniqueIndisponible.class).hasMessageContaining("pas horodaté");
            }
        }
    }

    @Test
    @DisplayName("l'exigence se lit au paramètre de l'établissement; sans valeur fixée, l'analyse la recommande")
    void parParametre() {
        ParametresDEssai depot = new ParametresDEssai(HORLOGE);
        CatalogueDesModules catalogue = CatalogueDesModules.constituer(List.of(DescripteurDeModule.declarer("plateforme",
                "1", Set.of(), Set.of("plateforme"), true).avecParametres(ExigencesDHorodatageParParametre.champs()
                .toArray(ChampDeConfiguration[]::new))));
        ExigencesDHorodatage exigences = new ExigencesDHorodatageParParametre(
                new ParametresDEtablissement(catalogue, depot, HORLOGE));

        for (DocumentAHorodater document : DocumentAHorodater.values()) {
            assertThat(exigences.exigence(GIM, document)).isEqualTo(document.recommandee());
            assertThat(ExigencesDHorodatage.recommandees().exigence(GIM, document)).isEqualTo(document.recommandee());
        }
        depot.avec(GIM, "plateforme", "horodatageNoteDIntervention", "requis");
        assertThat(exigences.exigence(GIM, DocumentAHorodater.NOTE_D_INTERVENTION)).isEqualTo(ExigenceDHorodatage.REQUIS);
    }

    @Test
    @DisplayName("l'écran ne propose l'horodatage obligatoire que si un fournisseur tiers est configuré")
    void valeursOffertes() {
        ChampDeConfiguration champ = ExigencesDHorodatageParParametre.champs().getFirst();
        CleDeModule plateforme = new CleDeModule("plateforme");
        assertThat(new ValeursOffertesDesVoiesDeSignature(OffreDesVoiesDeSignature.de(Map.of())).parmi(plateforme, champ))
                .containsExactly("non-requis", "si-offert");
        assertThat(new ValeursOffertesDesVoiesDeSignature(OffreDesVoiesDeSignature.de(Map.of(UsageDeSignature.SCEAU,
                Set.of("vinasign")))).parmi(plateforme, champ)).containsExactly("non-requis", "si-offert", "requis");
    }

    /** Un fournisseur qui annonce l'horodatage, et le tient ou non. */
    private record FournisseurQuiPromet(boolean tient) implements ServiceDeSignatureElectronique {

        @Override
        public String fournisseur() {
            return "promet";
        }

        @Override
        public boolean horodate() {
            return true;
        }

        @Override
        public SceauElectronique sceller(EmpreinteDuContenu empreinte) {
            return new SceauElectronique("promet", empreinte, Optional.of("QUJD"), tient, HORLOGE.instant());
        }

        @Override
        public VerificationDuSceau verifier(EmpreinteDuContenu empreinte, SceauElectronique sceau) {
            throw new UnsupportedOperationException();
        }
    }
}
