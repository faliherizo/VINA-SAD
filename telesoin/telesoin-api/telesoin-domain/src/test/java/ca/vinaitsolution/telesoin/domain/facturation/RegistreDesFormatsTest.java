package ca.vinaitsolution.telesoin.domain.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Versions, essais et mises en vigueur des formats de facture (critère 9.1, ADR-0110, US-463 CE-10). */
@DisplayName("Registre des formats de facture")
class RegistreDesFormatsTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant LE = Instant.parse("2027-03-10T15:00:00Z");
    private static final UUID EESAD = UUID.randomUUID();
    private static final UUID RESIDENCE = UUID.randomUUID();
    private static final String EMPREINTE = "a".repeat(64);

    private static FormatDeFacture version(Optional<UUID> prestataire, int numero) {
        return new FormatDeFacture(UUID.randomUUID(), ICI, prestataire, numero, " Minutes ",
                DescriptionDeFormat.tfp1(), "pil", LE);
    }

    private static EssaiDeFormat essai(FormatDeFacture version, int lues, int erreurs) {
        return new EssaiDeFormat(UUID.randomUUID(), version.identifiant(), EMPREINTE, lues, erreurs, "pil", LE);
    }

    private static RegistreDesFormats.Geste geste() {
        return new RegistreDesFormats.Geste(UUID.randomUUID(), "Format reçu", "pil", LE);
    }

    private static MiseEnVigueurDeFormat mise(Optional<UUID> prestataire, FormatDeFacture version) {
        return new MiseEnVigueurDeFormat(UUID.randomUUID(), prestataire,
                Optional.ofNullable(version).map(FormatDeFacture::identifiant), "motif", "pil", LE);
    }

    private static void refuse(ThrowingCallable geste) {
        assertThatThrownBy(geste).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("le format du prestataire l'emporte, puis celui de l'établissement, puis le livré")
    void precedence() {
        FormatDeFacture ici = version(Optional.empty(), 1);
        FormatDeFacture chezLui = version(Optional.of(EESAD), 1);
        RegistreDesFormats vide = RegistreDesFormats.vide();
        assertThat(vide.enVigueur(EESAD)).isEmpty();
        assertThat(vide.prochainNumero(Optional.empty())).isEqualTo(1);
        RegistreDesFormats registre = new RegistreDesFormats(List.of(ici, chezLui), List.of(),
                List.of(mise(Optional.empty(), ici), mise(Optional.of(EESAD), chezLui)));
        assertThat(registre.enVigueur(EESAD)).contains(chezLui);
        assertThat(registre.enVigueur(RESIDENCE)).contains(ici);
        assertThat(registre.prochainNumero(Optional.of(EESAD))).isEqualTo(2);
        assertThat(registre.prochainNumero(Optional.of(RESIDENCE))).isEqualTo(1);
        RegistreDesFormats rendu = new RegistreDesFormats(List.of(ici, chezLui), List.of(), List.of(
                mise(Optional.empty(), ici), mise(Optional.of(EESAD), chezLui), mise(Optional.of(EESAD), null)));
        assertThat(rendu.enVigueur(EESAD)).contains(ici);
        assertThat(chezLui.nom()).isEqualTo("Minutes");
    }

    @Test
    @DisplayName("CE-10 — on n'active qu'une version essayée avec succès, et qui n'est pas en vigueur")
    void activation() {
        FormatDeFacture version = version(Optional.of(EESAD), 1);
        FormatDeFacture autre = version(Optional.of(EESAD), 2);
        RegistreDesFormats enEchec = new RegistreDesFormats(List.of(version, autre),
                List.of(essai(version, 3, 1), essai(version, 0, 0), essai(autre, 1, 0)), List.of());
        assertThatThrownBy(() -> enEchec.activer(version.identifiant(), geste())).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("essai à blanc");
        assertThatThrownBy(() -> enEchec.activer(UUID.randomUUID(), geste())).isInstanceOf(RessourceIntrouvable.class);
        MiseEnVigueurDeFormat mise = enEchec.activer(autre.identifiant(), geste());
        assertThat(mise.format()).contains(autre.identifiant());
        assertThat(mise.prestataire()).contains(EESAD);
        RegistreDesFormats actif = new RegistreDesFormats(enEchec.versions(), enEchec.essais(), List.of(mise));
        assertThatThrownBy(() -> actif.activer(autre.identifiant(), geste())).hasMessageContaining("déjà en vigueur");
        assertThat(actif.retablir(Optional.of(EESAD), geste()).format()).isEmpty();
        assertThatThrownBy(() -> actif.retablir(Optional.empty(), geste())).hasMessageContaining("Aucun format propre");
        assertThat(actif.estEnVigueur(version)).isFalse();
    }

    @Test
    @DisplayName("une version, un essai et un changement sont complets; un changement est motivé")
    void complets() {
        UUID id = UUID.randomUUID();
        Optional<UUID> tous = Optional.empty();
        DescriptionDeFormat tfp1 = DescriptionDeFormat.tfp1();
        refuse(() -> new FormatDeFacture(null, ICI, tous, 1, "n", tfp1, "pil", LE));
        refuse(() -> new FormatDeFacture(id, null, tous, 1, "n", tfp1, "pil", LE));
        refuse(() -> new FormatDeFacture(id, ICI, null, 1, "n", tfp1, "pil", LE));
        refuse(() -> new FormatDeFacture(id, ICI, tous, 0, "n", tfp1, "pil", LE));
        refuse(() -> new FormatDeFacture(id, ICI, tous, 1, "=n", tfp1, "pil", LE));
        refuse(() -> new FormatDeFacture(id, ICI, tous, 1, "n", null, "pil", LE));
        refuse(() -> new FormatDeFacture(id, ICI, tous, 1, "n", tfp1, null, LE));
        refuse(() -> new FormatDeFacture(id, ICI, tous, 1, "n", tfp1, " ", LE));
        refuse(() -> new FormatDeFacture(id, ICI, tous, 1, "n", tfp1, "pil", null));
        refuse(() -> new EssaiDeFormat(null, id, EMPREINTE, 1, 0, "pil", LE));
        refuse(() -> new EssaiDeFormat(id, null, EMPREINTE, 1, 0, "pil", LE));
        refuse(() -> new EssaiDeFormat(id, id, null, 1, 0, "pil", LE));
        refuse(() -> new EssaiDeFormat(id, id, "abc", 1, 0, "pil", LE));
        refuse(() -> new EssaiDeFormat(id, id, EMPREINTE, -1, 0, "pil", LE));
        refuse(() -> new EssaiDeFormat(id, id, EMPREINTE, 1, -1, "pil", LE));
        refuse(() -> new EssaiDeFormat(id, id, EMPREINTE, 1, 0, null, LE));
        refuse(() -> new EssaiDeFormat(id, id, EMPREINTE, 1, 0, " ", LE));
        refuse(() -> new EssaiDeFormat(id, id, EMPREINTE, 1, 0, "pil", null));
        refuse(() -> new MiseEnVigueurDeFormat(null, tous, tous, "m", "pil", LE));
        refuse(() -> new MiseEnVigueurDeFormat(id, null, tous, "m", "pil", LE));
        refuse(() -> new MiseEnVigueurDeFormat(id, tous, null, "m", "pil", LE));
        refuse(() -> new MiseEnVigueurDeFormat(id, tous, tous, " ", "pil", LE));
        refuse(() -> new MiseEnVigueurDeFormat(id, tous, tous, "m", null, LE));
        refuse(() -> new MiseEnVigueurDeFormat(id, tous, tous, "m", " ", LE));
        refuse(() -> new MiseEnVigueurDeFormat(id, tous, tous, "m", "pil", null));
    }
}
