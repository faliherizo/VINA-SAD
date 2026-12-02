package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.communication.echanges.PartenairesDesEchanges.CompteDePartenaireAdmissible;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.CompteDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.FicheDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les adaptateurs des échanges tenus à la racine de composition (ADR-0182) : les partenaires admissibles lus du
 * répertoire — rattachement sans retrait, partenaire actif —, et l'entrepôt des pièces, dans un dossier réservé.
 */
@DisplayName("Adaptateurs des échanges : partenaires admissibles et entrepôt des pièces (ADR-0182)")
class AdaptateursDesEchangesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ContexteAutorisation CONTEXTE = new ContexteAutorisation("inf.roy", ICI, Set.of(), Set.of());
    private static final Instant LE = Instant.parse("2027-03-10T14:00:00Z");

    private final DepotPartenaires depot = mock(DepotPartenaires.class);
    private final PartenairesPourLesEchanges partenaires = new PartenairesPourLesEchanges(depot);

    private Partenaire partenaire(UUID identifiant, String nom, boolean actif) {
        Partenaire partenaire = mock(Partenaire.class);
        FicheDuPartenaire fiche = mock(FicheDuPartenaire.class);
        when(fiche.nom()).thenReturn(nom);
        when(partenaire.identifiant()).thenReturn(identifiant);
        when(partenaire.fiche()).thenReturn(fiche);
        when(partenaire.estActif()).thenReturn(actif);
        when(depot.partenaire(CONTEXTE, identifiant)).thenReturn(Optional.of(partenaire));
        return partenaire;
    }

    private static CompteDePartenaire rattachement(UUID partenaire, String compte, boolean retire) {
        CompteDePartenaire rattache = new CompteDePartenaire(UUID.randomUUID(), partenaire, ICI, compte, "admin", LE,
                Optional.empty());
        return retire ? rattache.retirer(new CompteDePartenaire.Retrait("admin", LE, "Départ")) : rattache;
    }

    @Test
    @DisplayName("un compte rattaché à un partenaire actif est admissible; ni un partenaire suspendu ni un compte retiré")
    void admissibles() {
        UUID eesad = UUID.randomUUID();
        UUID suspendu = UUID.randomUUID();
        Partenaire actif = partenaire(eesad, "EÉSAD de la Côte", true);
        Partenaire inactif = partenaire(suspendu, "Popote", false);
        when(depot.partenaires(CONTEXTE)).thenReturn(List.of(inactif, actif));
        when(depot.comptes(CONTEXTE, eesad)).thenReturn(List.of(rattachement(eesad, "eesad.paul", false),
                rattachement(eesad, "eesad.ancien", true), rattachement(eesad, "eesad.julie", false)));
        when(depot.rattachementActif(CONTEXTE, "eesad.julie")).thenReturn(Optional.of(rattachement(eesad,
                "eesad.julie", false)));
        when(depot.rattachementActif(CONTEXTE, "popote.jean")).thenReturn(Optional.of(rattachement(suspendu,
                "popote.jean", false)));
        when(depot.rattachementActif(CONTEXTE, "inf.roy")).thenReturn(Optional.empty());

        assertThat(partenaires.admissibles(CONTEXTE)).extracting(CompteDePartenaireAdmissible::compte)
                .containsExactly("eesad.julie", "eesad.paul");
        assertThat(partenaires.duCompte(CONTEXTE, "eesad.julie")).contains(
                new CompteDePartenaireAdmissible("eesad.julie", eesad, "EÉSAD de la Côte"));
        assertThat(partenaires.duCompte(CONTEXTE, "popote.jean")).isEmpty();
        assertThat(partenaires.duCompte(CONTEXTE, "inf.roy")).isEmpty();
    }

    @Test
    @DisplayName("les pièces se rangent sous l'établissement, dans le dossier réservé aux échanges")
    void entrepot() {
        EntrepotDeDocuments entrepot = mock(EntrepotDeDocuments.class);
        PiecesDEchangeALEntrepot pieces = new PiecesDEchangeALEntrepot(entrepot);
        UUID piece = UUID.randomUUID();
        byte[] chiffre = {1, 2, 3};
        when(entrepot.lire(ICI, PiecesDEchangeALEntrepot.DOSSIER_DES_ECHANGES, piece)).thenReturn(chiffre);

        pieces.deposer(ICI, piece, chiffre);

        verify(entrepot).deposer(ICI, PiecesDEchangeALEntrepot.DOSSIER_DES_ECHANGES, piece, chiffre);
        assertThat(pieces.lire(ICI, piece)).isEqualTo(chiffre);
    }
}
