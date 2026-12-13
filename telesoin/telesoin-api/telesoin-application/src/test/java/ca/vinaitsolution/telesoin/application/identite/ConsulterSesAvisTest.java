package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.CompteEtFusionEnMemoire;
import ca.vinaitsolution.telesoin.domain.identite.AvisAuCompte;
import ca.vinaitsolution.telesoin.domain.identite.AvisIntrouvable;
import ca.vinaitsolution.telesoin.domain.identite.NatureDAvisAuCompte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-647 (ADR-0244) — les avis du compte de la session, montrés à la connexion jusqu'à en prendre connaissance. */
@DisplayName("Avis du compte de l'usager (US-647)")
class ConsulterSesAvisTest {

    private static final IdentifiantEtablissement SQ_CN = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-12-12T14:00:00Z");

    private final CompteEtFusionEnMemoire.Avis avis = new CompteEtFusionEnMemoire.Avis();
    private final ConsulterSesAvis consulter = new ConsulterSesAvis(avis, Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    private static ContexteAutorisation usager(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("dossier-rita", etablissement, Set.of(), Set.of(Role.ROLE_TS_USAGER));
    }

    private UUID emettre(String compte, IdentifiantEtablissement etablissement) {
        UUID identifiant = UUID.randomUUID();
        avis.enregistrer(new AvisAuCompte(identifiant, etablissement, compte, NatureDAvisAuCompte.DOSSIER_REGROUPE,
                UUID.randomUUID(), MAINTENANT.minusSeconds(60), Optional.empty()));
        return identifiant;
    }

    @Test
    @DisplayName("les avis non lus du compte de la session, puis plus rien une fois pris en connaissance")
    void nonLusPuisLus() {
        UUID identifiant = emettre("rita-verse", SQ_CN);
        emettre("autre-compte", SQ_CN);

        assertThat(consulter.nonLus(usager(SQ_CN), "rita-verse")).singleElement().satisfies(vue -> {
            assertThat(vue.identifiant()).isEqualTo(identifiant.toString());
            assertThat(vue.nature()).isEqualTo("DOSSIER_REGROUPE");
            assertThat(vue.emisLe()).isEqualTo(MAINTENANT.minusSeconds(60).toString());
        });

        consulter.prendreConnaissance(usager(SQ_CN), "rita-verse", identifiant);
        consulter.prendreConnaissance(usager(SQ_CN), "rita-verse", identifiant);

        assertThat(consulter.nonLus(usager(SQ_CN), "rita-verse")).isEmpty();
        assertThat(avis.contenu).filteredOn(un -> un.identifiant().equals(identifiant))
                .singleElement().satisfies(lu -> assertThat(lu.luLe()).contains(MAINTENANT));
    }

    @Test
    @DisplayName("sans compte de connexion, aucun avis")
    void sansCompte() {
        emettre("rita-verse", SQ_CN);

        assertThat(consulter.nonLus(usager(SQ_CN), "")).isEmpty();
        assertThat(consulter.nonLus(usager(SQ_CN), null)).isEmpty();
    }

    @Test
    @DisplayName("l'avis d'un autre compte ou d'un autre établissement est introuvable, comme un avis inexistant")
    void autreCompte() {
        UUID autre = emettre("autre-compte", SQ_CN);
        UUID ailleurs = emettre("rita-verse", IdentifiantEtablissement.abitibiTemiscamingue());

        assertThatThrownBy(() -> consulter.prendreConnaissance(usager(SQ_CN), "rita-verse", autre))
                .isInstanceOf(AvisIntrouvable.class);
        assertThatThrownBy(() -> consulter.prendreConnaissance(usager(SQ_CN), "rita-verse", ailleurs))
                .isInstanceOf(AvisIntrouvable.class);
        assertThat(consulter.nonLus(usager(SQ_CN), "rita-verse")).isEmpty();
    }
}
