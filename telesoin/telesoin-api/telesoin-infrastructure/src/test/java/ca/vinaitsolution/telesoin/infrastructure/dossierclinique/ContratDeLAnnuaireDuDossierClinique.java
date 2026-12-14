package ca.vinaitsolution.telesoin.infrastructure.dossierclinique;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.AnnuaireDossierClinique;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link AnnuaireDossierClinique} (ADR-0066, US-651), joué contre l'annuaire FHIR raccordé à un
 * serveur FHIR local et à HAPI FHIR JPA, la doublure de la démonstration. L'annuaire connaît au moins Louise Tremblay
 * ({@code TREL48031212}) : il la trouve par son nom sans égard à la casse, par son numéro, et ne rend personne pour un
 * numéro inconnu. Un DCI injoignable ne fait jamais tomber l'écran : rien n'est rendu, sans exception.
 */
public abstract class ContratDeLAnnuaireDuDossierClinique {

    protected static final NumeroAssuranceMaladie LOUISE = new NumeroAssuranceMaladie("TREL48031212");

    /** L'annuaire, raccordé à un DCI qui connaît Louise Tremblay. */
    protected abstract AnnuaireDossierClinique annuaire();

    /** Le même annuaire, raccordé à un DCI injoignable. */
    protected abstract AnnuaireDossierClinique annuaireInjoignable();

    @Test
    @DisplayName("contrat : une recherche par nom, sans égard à la casse, rend l'identité complète")
    void parNom() {
        assertThat(annuaire().rechercher("tremblay")).filteredOn(identite -> identite.nam().equals(LOUISE))
                .singleElement().satisfies(identite -> {
                    assertThat(identite.nom()).isEqualTo("Tremblay");
                    assertThat(identite.prenom()).isEqualTo("Louise");
                    assertThat(identite.dateDeNaissance()).isNotNull();
                });
    }

    @Test
    @DisplayName("contrat : par numéro, la personne et elle seule; un numéro inconnu ne rend personne")
    void parNumero() {
        assertThat(annuaire().parNam(LOUISE)).map(Usager.Identite::prenom).contains("Louise");
        assertThat(annuaire().rechercher(LOUISE.valeur())).extracting(Usager.Identite::nam).containsExactly(LOUISE);
        assertThat(annuaire().parNam(new NumeroAssuranceMaladie("BOUJ37110506"))).isEmpty();
    }

    @Test
    @DisplayName("contrat : la source se nomme, pour que l'écran dise d'où vient l'identité")
    void source() {
        assertThat(annuaire().libelleSource()).isNotBlank();
    }

    @Test
    @DisplayName("contrat : un DCI injoignable ne rend rien, sans exception")
    void injoignable() {
        assertThat(annuaireInjoignable().rechercher("tremblay")).isEmpty();
        assertThat(annuaireInjoignable().parNam(LOUISE)).isEmpty();
    }
}
