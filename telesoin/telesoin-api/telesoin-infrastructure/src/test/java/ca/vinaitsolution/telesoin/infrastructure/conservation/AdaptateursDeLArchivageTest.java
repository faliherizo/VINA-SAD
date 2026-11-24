package ca.vinaitsolution.telesoin.infrastructure.conservation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** ADR-0092 — les adaptateurs qui relient l'archivage à l'entrepôt de documents et au registre des usagers. */
@DisplayName("Adaptateurs de l'archivage (ADR-0092)")
class AdaptateursDeLArchivageTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();

    @Test
    @DisplayName("le paquet est chiffré au repos à l'entrepôt de l'usager, et relu déchiffré")
    void entrepot() {
        Map<String, byte[]> contenus = new HashMap<>();
        EntrepotDeDocuments documents = new EntrepotDeDocuments() {
            @Override
            public void deposer(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece,
                                byte[] chiffre) {
                contenus.put(usager.valeur() + "/" + piece, chiffre);
            }

            @Override
            public byte[] lire(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece) {
                return contenus.get(usager.valeur() + "/" + piece);
            }

            @Override
            public int effacerLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
                return 0;
            }

            @Override
            public int effacerLEtablissement(IdentifiantEtablissement etablissement) {
                return 0;
            }

            @Override
            public int effacerDesPieces(IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                        Set<UUID> pieces) {
                return 0;
            }
        };
        ChiffrementDesDonnees inverse = new ChiffrementDesDonnees() {
            @Override
            public byte[] chiffrer(IdentifiantEtablissement etablissement, byte[] clair) {
                byte[] chiffre = clair.clone();
                for (int i = 0; i < chiffre.length / 2; i++) {
                    byte octet = chiffre[i];
                    chiffre[i] = chiffre[chiffre.length - 1 - i];
                    chiffre[chiffre.length - 1 - i] = octet;
                }
                return chiffre;
            }

            @Override
            public byte[] dechiffrer(IdentifiantEtablissement etablissement, byte[] chiffre) {
                return chiffrer(etablissement, chiffre);
            }
        };
        EntrepotDesArchivesParLesDocuments entrepot = new EntrepotDesArchivesParLesDocuments(documents, inverse);
        UUID usager = UUID.randomUUID();
        UUID paquet = UUID.randomUUID();

        entrepot.deposer(ICI, usager, paquet, "PK-archive".getBytes(StandardCharsets.UTF_8));

        assertThat(new String(contenus.get(usager + "/" + paquet), StandardCharsets.UTF_8)).isEqualTo("evihcra-KP");
        assertThat(new String(entrepot.lire(ICI, usager, paquet), StandardCharsets.UTF_8)).isEqualTo("PK-archive");
    }

    @Test
    @DisplayName("les noms des usagers archivés se lisent au registre, en une interrogation")
    void noms() {
        Usager rita = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), "Tremblay",
                "Rita", LocalDate.of(1948, 5, 31), null, null), SourceUsager.SAISIE_MANUELLE, Instant.EPOCH, "essai");
        DepotUsagers registre = new DepotUsagers() {
            @Override
            public void enregistrer(Usager usager) {
                throw new UnsupportedOperationException();
            }

            @Override
            public Optional<Usager> parIdentifiant(ContexteAutorisation contexte, IdentifiantUsager identifiant) {
                return Optional.empty();
            }

            @Override
            public Optional<Usager> parNam(ContexteAutorisation contexte, NumeroAssuranceMaladie nam) {
                return Optional.empty();
            }

            @Override
            public Page<Usager> rechercher(ContexteAutorisation contexte, String terme, Pagination pagination) {
                return Page.de(List.of(), pagination, 0);
            }

            @Override
            public Page<Usager> rechercher(ContexteAutorisation contexte, String terme, Pagination pagination,
                                           Restriction restriction) {
                return Page.de(List.of(), pagination, 0);
            }

            @Override
            public List<Usager> parIdentifiants(ContexteAutorisation contexte,
                                                Collection<IdentifiantUsager> identifiants) {
                return identifiants.contains(rita.identifiant()) ? List.of(rita) : List.of();
            }
        };
        ContexteAutorisation contexte = ContexteAutorisation.systeme(ICI);

        assertThat(new NomsDesUsagersParLeRegistre(registre).noms(contexte,
                Arrays.asList(rita.identifiant().valeur(), UUID.randomUUID())))
                .containsExactly(Map.entry(rita.identifiant().valeur(), "Tremblay, Rita"));
    }
}
