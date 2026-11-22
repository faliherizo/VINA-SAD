package ca.vinaitsolution.telesoin.domain.intervention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Service au titre duquel une intervention a été faite (critère 3.6, ADR-0042)")
class ServiceDeLaNoteTest {

    private static final IdentifiantValeur VISITE = new IdentifiantValeur(
            UUID.fromString("0000000a-0000-4000-8000-000000000001"));
    private static final IdentifiantValeur SOINS = new IdentifiantValeur(
            UUID.fromString("0000000b-0000-4000-8000-000000000001"));
    private static final IdentifiantUsager USAGER = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-22T12:00:00Z");

    private static NoteIntervention note() {
        return NoteIntervention.consigner(USAGER, ICI, VISITE, "Visite à domicile.", Duration.ofMinutes(30), null,
                "inf.tremblay", MAINTENANT, MAINTENANT);
    }

    @Test
    @DisplayName("une note consignée n'a pas de service tant qu'on ne le précise pas")
    void sansService() {
        assertThat(note().service()).isEmpty();
        assertThat(note().serviceOffert()).isNull();
    }

    @Test
    @DisplayName("rattachée à un service, la note reste la même note, avec ce service")
    void auService() {
        NoteIntervention originale = note();
        NoteIntervention rattachee = originale.auService(SOINS);
        assertThat(rattachee.service()).contains(SOINS);
        assertThat(rattachee.identifiant()).isEqualTo(originale.identifiant());
        assertThat(rattachee.resume()).isEqualTo(originale.resume());
        assertThat(rattachee.consigneeA()).isEqualTo(originale.consigneeA());
    }

    @Test
    @DisplayName("une rectification garde le service de la note qu'elle corrige, et n'en reçoit pas d'autre")
    void rectification() {
        NoteIntervention originale = note().auService(SOINS);
        NoteIntervention rectification = originale.rectifier("Visite à domicile : plaie propre.",
                RegleDeConsignation.parDefaut(ICI, NatureDeConsignation.TYPE_DE_NOTE,
                        VISITE.valeur().toString()).motif("Précision clinique"), "inf.gagnon", MAINTENANT);
        assertThat(rectification.service()).contains(SOINS);
        assertThatThrownBy(() -> rectification.auService(SOINS)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("garde le service");
    }

    @Test
    @DisplayName("le brouillon porte le service choisi; sans service, il n'en a pas")
    void brouillon() {
        assertThat(new BrouillonDeNote.Contenu(VISITE, "Visite", 30, null, SOINS).service()).isEqualTo(SOINS);
        assertThat(new BrouillonDeNote.Contenu(VISITE, "Visite", 30, null).service()).isNull();
        assertThat(BrouillonDeNote.Contenu.VIDE.service()).isNull();
    }
}
