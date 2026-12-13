package ca.vinaitsolution.telesoin.application.suivi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FacturationDesUsagersEnMemoire;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DemandeDeTypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Type de suivi court ou long terme de l'épisode ouvert (US-630, B.4 point 2)")
class DeclarerLeTypeDeSuiviTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager RITA = new IdentifiantUsager(new UUID(0x630, 1));
    private static final ContexteAutorisation INFIRMIERE = new ContexteAutorisation("inf1", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_INTERVENANT));
    // 2027-03-01 02:00 UTC : encore le 28 février à Toronto — le premier jour suit le calendrier de l'établissement.
    private static final Instant ACTIVATION = Instant.parse("2027-03-01T02:00:00Z");

    private final DepotsEnMemoire.Episodes episodes = new DepotsEnMemoire.Episodes();
    private final FacturationDesUsagersEnMemoire types = new FacturationDesUsagersEnMemoire();
    private final DeclarerLeTypeDeSuivi declarer = new DeclarerLeTypeDeSuivi(episodes, types,
            etablissement -> Clock.fixed(Instant.parse("2027-03-02T15:00:00Z"), ZoneId.of("America/Toronto")));

    {
        episodes.enregistrer(EpisodeSuivi.activer(OuvertureEpisode.priseEnCharge(RITA, ICI, null), ACTIVATION, "inf1"));
    }

    @Test
    @DisplayName("sans déclaration, l'épisode est long terme; la fin prévue en déduit le court terme")
    void deduction() {
        DeclarerLeTypeDeSuivi.VueDuTypeDeSuivi avant = declarer.consulter(INFIRMIERE, RITA);
        assertThat(avant.type()).isEqualTo("LONG_TERME");
        assertThat(avant.declare()).isFalse();
        assertThat(avant.debut()).isEqualTo(LocalDate.of(2027, 2, 28));

        DeclarerLeTypeDeSuivi.VueDuTypeDeSuivi apres = declarer.declarer(INFIRMIERE, RITA,
                new DemandeDeTypeDeSuivi(LocalDate.of(2027, 4, 15), null, null));

        assertThat(apres.type()).isEqualTo("COURT_TERME");
        assertThat(apres.declare()).isTrue();
        assertThat(apres.finPrevue()).isEqualTo(LocalDate.of(2027, 4, 15));
        assertThat(apres.historique()).singleElement().satisfies(declaration -> {
            assertThat(declaration.auteur()).isEqualTo("inf1");
            assertThat(declaration.decideeLe()).isEqualTo(Instant.parse("2027-03-02T15:00:00Z"));
        });
    }

    @Test
    @DisplayName("un changement se motive et s'ajoute à l'historique")
    void changement() {
        declarer.declarer(INFIRMIERE, RITA, new DemandeDeTypeDeSuivi(LocalDate.of(2027, 4, 15), null, null));
        assertThatThrownBy(() -> declarer.declarer(INFIRMIERE, RITA,
                new DemandeDeTypeDeSuivi(null, TypeDeSuivi.LONG_TERME, null))).isInstanceOf(RegleMetierViolee.class);

        DeclarerLeTypeDeSuivi.VueDuTypeDeSuivi change = declarer.declarer(INFIRMIERE, RITA,
                new DemandeDeTypeDeSuivi(null, TypeDeSuivi.LONG_TERME, "Suivi prolongé : maladie chronique"));

        assertThat(change.type()).isEqualTo("LONG_TERME");
        assertThat(change.historique()).extracting(DeclarerLeTypeDeSuivi.VueDeDeclaration::type)
                .containsExactly("COURT_TERME", "LONG_TERME");
        assertThat(change.historique().get(1).motif()).isEqualTo("Suivi prolongé : maladie chronique");
    }

    @Test
    @DisplayName("refus par défaut sans la permission de gérer le suivi; aucun épisode ouvert, rien à classer")
    void refus() {
        ContexteAutorisation administration = new ContexteAutorisation("admin", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
        assertThatThrownBy(() -> declarer.consulter(administration, RITA)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> declarer.consulter(INFIRMIERE, new IdentifiantUsager(new UUID(0x630, 2))))
                .isInstanceOf(RessourceIntrouvable.class);
        ContexteAutorisation ailleurs = new ContexteAutorisation("inf2",
                IdentifiantEtablissement.abitibiTemiscamingue(), Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));
        assertThatThrownBy(() -> declarer.consulter(ailleurs, RITA)).isInstanceOf(RessourceIntrouvable.class);
    }
}
