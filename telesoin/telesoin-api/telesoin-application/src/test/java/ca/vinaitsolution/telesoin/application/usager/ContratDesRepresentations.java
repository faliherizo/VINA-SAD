package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotInaptitudes;
import ca.vinaitsolution.telesoin.domain.usager.DepotRepresentations;
import ca.vinaitsolution.telesoin.domain.usager.GesteDuPersonnel;
import ca.vinaitsolution.telesoin.domain.usager.InaptitudeDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.MotifDeFinDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.PieceJustificative;
import ca.vinaitsolution.telesoin.domain.usager.QualiteDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.Representation;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports de la représentation (US-646, ADR-0263), exécuté contre chaque implémentation — en mémoire, JPA sur
 * PostgreSQL et sur SQL Server — pour qu'elles se substituent l'une à l'autre (LSP) : relues à l'identique, rien ne
 * s'efface, rien ne franchit l'établissement.
 */
public abstract class ContratDesRepresentations {

    private static final Instant LE = Instant.parse("2026-12-14T15:00:00Z");
    private static final LocalDate JOUR = LocalDate.of(2026, 12, 14);

    protected abstract DepotRepresentations representations();

    protected abstract DepotInaptitudes inaptitudes();

    /** Un établissement neuf, où les dépôts n'ont encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    /** Une valeur neuve du référentiel des qualités, dans cet établissement. */
    protected IdentifiantValeur valeurDeQualite(IdentifiantEtablissement etablissement) {
        return new IdentifiantValeur(UUID.randomUUID());
    }

    private QualiteDeRepresentation tuteur(IdentifiantEtablissement ici) {
        return new QualiteDeRepresentation(valeurDeQualite(ici), true, false);
    }

    private QualiteDeRepresentation proche(IdentifiantEtablissement ici) {
        return new QualiteDeRepresentation(valeurDeQualite(ici), false, false);
    }

    private static GesteDuPersonnel geste(String par, long secondes) {
        return new GesteDuPersonnel(par, LE.plusSeconds(secondes), JOUR);
    }

    private Representation parCompte(IdentifiantEtablissement ici, IdentifiantUsager usager, long secondes) {
        return Representation.designer(UUID.randomUUID(), new Representation.Designation(
                new Representation.Ouverture(usager, ici, "Paul Roy"), new Representation.Titre(tuteur(ici),
                        Optional.of(new PieceJustificative("Jugement de tutelle", "500-14-000123")),
                        JOUR.plusMonths(12))),
                Representation.Lien.parCompte("paul.roy", UUID.randomUUID()), geste("inf.julie", secondes));
    }

    private Representation parInvitation(IdentifiantEtablissement ici, IdentifiantUsager usager,
                                                UUID invitation) {
        return Representation.designer(UUID.randomUUID(), new Representation.Designation(
                new Representation.Ouverture(usager, ici, "Hélène Côté"), new Representation.Titre(proche(ici),
                        Optional.empty(), JOUR.plusMonths(6))),
                Representation.Lien.parInvitation(invitation), geste("inf.julie", 30));
    }

    /** Tout ce qu'une représentation retient, pour la comparer relue. */
    private static List<Object> photo(Representation representation) {
        return List.of(representation.identifiant(), representation.usager(), representation.etablissement(),
                representation.nom(), representation.titre(), representation.lien(), representation.designation(),
                representation.derniereRevue(), representation.avis(), representation.fin());
    }

    private static List<List<Object>> photos(List<Representation> representations) {
        return representations.stream().map(ContratDesRepresentations::photo).toList();
    }

    @Test
    @DisplayName("relues à l'identique, les plus récentes d'abord; un autre établissement n'en voit rien")
    void relues() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantEtablissement ailleurs = etablissement();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        Representation ancienne = parCompte(ici, usager, 0);
        Representation recente = parInvitation(ici, usager, UUID.randomUUID());
        Representation autre = parCompte(ailleurs, usager, 0);
        representations().enregistrer(ancienne);
        representations().enregistrer(recente);
        representations().enregistrer(autre);

        assertThat(photos(representations().deLaFiche(ContexteAutorisation.systeme(ici), usager)))
                .containsExactly(photo(recente), photo(ancienne));
        assertThat(photos(representations().deLaFiche(ContexteAutorisation.systeme(ailleurs), usager)))
                .containsExactly(photo(autre));
    }

    @Test
    @DisplayName("revue, avis et fin se retiennent; terminée, elle n'est plus en vigueur, mais demeure")
    void suite() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        Representation representation = parCompte(ici, usager, 0);
        Representation autre = parCompte(ici, new IdentifiantUsager(UUID.randomUUID()), 10);
        representations().enregistrer(representation);
        representations().enregistrer(autre);

        representation.reviser(new Representation.Titre(proche(ici), Optional.empty(), JOUR.plusMonths(24)),
                geste("inf.marc", 60));
        representation.noterLAvisDeRevue(LE.plusSeconds(90));
        representation.noterLAvisDeSeuil(LE.plusSeconds(120));
        representation.terminer(MotifDeFinDeRepresentation.SEUIL_D_AGE_ATTEINT, geste("systeme", 120));
        representations().enregistrer(representation);

        ContexteAutorisation systeme = ContexteAutorisation.systeme(ici);
        assertThat(photos(representations().deLaFiche(systeme, usager))).containsExactly(photo(representation));
        assertThat(photos(representations().enVigueur(systeme))).containsExactly(photo(autre));
        assertThat(representations().enVigueur(ContexteAutorisation.systeme(etablissement()))).isEmpty();
    }

    @Test
    @DisplayName("en attente de l'invitation : trouvée par l'invitation tant qu'elle n'est ni liée ni terminée")
    void enAttente() {
        IdentifiantEtablissement ici = etablissement();
        ContexteAutorisation systeme = ContexteAutorisation.systeme(ici);
        UUID invitation = UUID.randomUUID();
        Representation enAttente = parInvitation(ici, new IdentifiantUsager(UUID.randomUUID()), invitation);
        representations().enregistrer(enAttente);

        assertThat(representations().enAttenteDeLInvitation(systeme, invitation).map(ContratDesRepresentations::photo))
                .contains(photo(enAttente));
        assertThat(representations().enAttenteDeLInvitation(ContexteAutorisation.systeme(etablissement()), invitation))
                .isEmpty();
        assertThat(representations().enAttenteDeLInvitation(systeme, UUID.randomUUID())).isEmpty();

        enAttente.lier("u7kq-3mpx-9w", UUID.randomUUID());
        representations().enregistrer(enAttente);
        assertThat(representations().enAttenteDeLInvitation(systeme, invitation)).isEmpty();
        assertThat(photos(representations().enVigueur(systeme))).containsExactly(photo(enAttente));

        UUID autreInvitation = UUID.randomUUID();
        Representation terminee = parInvitation(ici, new IdentifiantUsager(UUID.randomUUID()), autreInvitation);
        terminee.terminer(MotifDeFinDeRepresentation.RETRAIT_PAR_L_EQUIPE, geste("inf.julie", 60));
        representations().enregistrer(terminee);
        assertThat(representations().enAttenteDeLInvitation(systeme, autreInvitation)).isEmpty();
    }

    @Test
    @DisplayName("les inaptitudes : relues à l'identique, levée comprise, les plus récentes d'abord, cloisonnées")
    void inaptitudesRelues() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        ContexteAutorisation systeme = ContexteAutorisation.systeme(ici);
        InaptitudeDeLUsager levee = InaptitudeDeLUsager.consigner(UUID.randomUUID(), new InaptitudeDeLUsager.Constat(
                usager, ici, JOUR.minusDays(30), "Première évaluation"), geste("inf.julie", 0));
        levee.lever(geste("inf.marc", 30));
        InaptitudeDeLUsager enVigueur = InaptitudeDeLUsager.consigner(UUID.randomUUID(),
                new InaptitudeDeLUsager.Constat(usager, ici, JOUR, "Tutelle au majeur"), geste("inf.julie", 60));
        inaptitudes().enregistrer(levee);
        inaptitudes().enregistrer(enVigueur);

        assertThat(inaptitudes().deLaFiche(systeme, usager)).extracting(ContratDesRepresentations::photo)
                .containsExactly(photo(enVigueur), photo(levee));
        assertThat(inaptitudes().enVigueur(systeme, usager).map(ContratDesRepresentations::photo))
                .contains(photo(enVigueur));
        assertThat(inaptitudes().deLaFiche(ContexteAutorisation.systeme(etablissement()), usager)).isEmpty();
    }

    private static List<Object> photo(InaptitudeDeLUsager inaptitude) {
        return List.of(inaptitude.identifiant(), inaptitude.usager(), inaptitude.etablissement(),
                inaptitude.constateeLe(), inaptitude.precision(), inaptitude.consignation(), inaptitude.levee());
    }
}
