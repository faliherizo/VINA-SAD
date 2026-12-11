package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.demande.ChangementDePriorite;
import ca.vinaitsolution.telesoin.domain.demande.InscriptionEnListeDAttente;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.rapport.CibleDIndicateur;
import ca.vinaitsolution.telesoin.domain.rapport.IndicateurCible;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDeCible;
import ca.vinaitsolution.telesoin.domain.rapport.StatistiqueCiblee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Entités du pilote JPA (US-609-h0, ADR-0229) : l'identifiant attribué par l'application est celui que Spring Data
 * voit, une ligne neuve s'insère sans relecture puis cesse d'être neuve; la clé d'un port d'attache est une valeur.
 */
@DisplayName("Entités du pilote JPA : identifiant attribué, ligne neuve, clé composite")
class EntitesDuPiloteJpaTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("T-ENTITES");
    private static final Instant LE = Instant.parse("2026-11-02T13:00:00Z");

    private static InscriptionEnListeDAttente inscription() {
        return InscriptionEnListeDAttente.reconstituer(new InscriptionEnListeDAttente.Fiche(UUID.randomUUID(),
                UUID.randomUUID(), ICI, new IdentifiantUsager(UUID.randomUUID()), new IdentifiantValeur(UUID.randomUUID()),
                new IdentifiantEquipe(UUID.randomUUID()), LE, "essai"), new IdentifiantValeur(UUID.randomUUID()), null);
    }

    @Test
    @DisplayName("une cible neuve porte l'identifiant de sa version; relue ou insérée, elle n'est plus neuve")
    void cibleNeuvePuisConnue() {
        UUID identifiant = UUID.randomUUID();
        CibleDIndicateurJpa ligne = CibleDIndicateurJpa.de(new CibleDIndicateur(identifiant, ICI,
                IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE, PorteeDeCible.ETABLISSEMENT, null,
                new CibleDIndicateur.Validite(LocalDate.of(2026, 1, 1), null), null,
                new CibleDIndicateur.Declaration("pilote", LE)));

        assertThat(ligne.getId()).isEqualTo(identifiant);
        assertThat(ligne.isNew()).isTrue();
        ligne.connue();
        assertThat(ligne.isNew()).isFalse();
    }

    @Test
    @DisplayName("une inscription et un changement de priorité portent l'identifiant du domaine")
    void inscriptionEtChangement() {
        InscriptionEnListeDAttente inscription = inscription();
        UUID ligne = UUID.randomUUID();
        ChangementDePriorite changement = new ChangementDePriorite(ligne, null, inscription.priorite(), "essai", LE,
                null);

        assertThat(InscriptionEnListeDAttenteJpa.de(inscription).getId()).isEqualTo(inscription.identifiant());
        assertThat(ChangementDePrioriteJpa.de(inscription, changement, 1).getId()).isEqualTo(ligne);
        assertThat(ChangementDePrioriteJpa.de(inscription, changement, 1).versDomaine()).isEqualTo(changement);
    }

    @Test
    @DisplayName("la clé d'un port d'attache vaut par son établissement et son intervenant")
    void cleDUnPort() {
        PortDAttacheJpa.Cle cle = new PortDAttacheJpa.Cle("A", "inf.roy");

        assertThat(cle).isEqualTo(new PortDAttacheJpa.Cle("A", "inf.roy"))
                .hasSameHashCodeAs(new PortDAttacheJpa.Cle("A", "inf.roy"))
                .isNotEqualTo(new PortDAttacheJpa.Cle("B", "inf.roy"))
                .isNotEqualTo(new PortDAttacheJpa.Cle("A", "inf.allard"))
                .isNotEqualTo(new PortDAttacheJpa.Cle())
                .isNotEqualTo("A/inf.roy");
    }
}
