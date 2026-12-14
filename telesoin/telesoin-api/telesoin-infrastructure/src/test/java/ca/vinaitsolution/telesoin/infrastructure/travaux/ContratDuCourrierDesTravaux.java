package ca.vinaitsolution.telesoin.infrastructure.travaux;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.travaux.AnnonceDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.CourrierDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.MessageDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.NatureDeLAvis;
import ca.vinaitsolution.telesoin.domain.travaux.PlageDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PorteeDesTravaux;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link CourrierDesTravaux} (Devis 14.8, ADR-0187, US-651), joué contre le relais d'essai et
 * contre Mailpit : l'avis arrive au pilote de l'établissement, en français puis en anglais, avec le motif dans chaque
 * langue; un transport en panne rend faux, sans lever.
 */
public abstract class ContratDuCourrierDesTravaux {

    protected static final String DESTINATAIRE = "line.arsenault@demonstration.invalid";

    /** Le courrier, son transport configuré. */
    protected abstract CourrierDesTravaux courrier();

    /** Le même courrier, sans adresse d'expédition. */
    protected abstract CourrierDesTravaux courrierNonConfigure();

    /** Fait tomber le transport en panne. */
    protected abstract void tomberEnPanne();

    /** Ce que le transport a reçu : sujet, saut de ligne, texte. */
    protected abstract List<String> remis();

    /** À qui le transport a remis, dans l'ordre. */
    protected abstract List<String> destinataires();

    private static MessageDeTravaux annonce() {
        FenetreDeTravaux fenetre = FenetreDeTravaux.annoncer(UUID.randomUUID(), new AnnonceDeTravaux(
                EnvironnementDesTravaux.PRODUCTION, new PlageDeTravaux(Instant.parse("2027-02-16T06:00:00Z"),
                Instant.parse("2027-02-16T08:00:00Z")), PorteeDesTravaux.deTouteLaPlateforme(),
                new AnnonceDeTravaux.Motif("Mise à niveau de PostgreSQL", "PostgreSQL upgrade"),
                new AnnonceDeTravaux.Regime(false, true)), new FenetreDeTravaux.Signature("exploitant",
                Instant.parse("2027-01-04T15:00:00Z")));
        return new MessageDeTravaux(new MessageDeTravaux.Destinataire("Capitale-Nationale", "Line Arsenault",
                DESTINATAIRE), NatureDeLAvis.ANNONCE, fenetre);
    }

    @Test
    @DisplayName("contrat : disponible seulement avec son transport et son adresse d'expédition")
    void disponibilite() {
        assertThat(courrier().estDisponible()).isTrue();
        assertThat(courrierNonConfigure().estDisponible()).isFalse();
    }

    @Test
    @DisplayName("contrat : l'avis arrive au pilote, en français puis en anglais, avec le motif dans chaque langue")
    void avisRemis() {
        assertThat(courrier().envoyer(annonce())).isTrue();

        assertThat(destinataires()).containsExactly(DESTINATAIRE);
        assertThat(remis()).singleElement().satisfies(texte -> assertThat(texte)
                .contains("Mise à niveau de PostgreSQL", "PostgreSQL upgrade", "Line Arsenault")
                .doesNotContain("{{"));
    }

    @Test
    @DisplayName("contrat : un transport en panne rend faux, sans lever")
    void panne() {
        tomberEnPanne();

        assertThat(courrier().envoyer(annonce())).isFalse();
        assertThat(remis()).isEmpty();
    }
}
