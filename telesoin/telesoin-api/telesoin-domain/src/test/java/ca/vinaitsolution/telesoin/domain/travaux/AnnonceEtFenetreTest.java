package ca.vinaitsolution.telesoin.domain.travaux;

import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.ANNONCE;
import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.a;
import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.cle;
import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.fenetre;
import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.plage;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-586 (ADR-0187) — l'annonce, sa portée et son motif; la fenêtre et son annulation; la trace d'un avis. */
class AnnonceEtFenetreTest {

    private static final IdentifiantEtablissement GASPESIE = new IdentifiantEtablissement("SQ-GIM");
    private static final PlageDeTravaux PLAGE = plage("2027-02-02T06:00", "2027-02-02T08:00");
    private static final AnnonceDeTravaux.Motif MOTIF = new AnnonceDeTravaux.Motif("Mise à niveau", null);
    private static final AnnonceDeTravaux.Regime REGIME = new AnnonceDeTravaux.Regime(false, true);

    @Test
    @DisplayName("la portée : toute la plateforme, ou au moins un établissement nommé")
    void portee() {
        PorteeDesTravaux toute = new PorteeDesTravaux(true, Set.of(GASPESIE));
        assertThat(toute.etablissements()).isEmpty();
        assertThat(toute.touche(GASPESIE)).isTrue();
        PorteeDesTravaux nommee = PorteeDesTravaux.des(Set.of(GASPESIE));
        assertThat(nommee.touche(GASPESIE)).isTrue();
        assertThat(nommee.touche(IdentifiantEtablissement.capitaleNationale())).isFalse();
        assertThat(cle(catchThrowable(() -> new PorteeDesTravaux(false, null))))
                .isEqualTo("refus.domaine.travaux.portee-vide");
        assertThat(cle(catchThrowable(() -> PorteeDesTravaux.des(Set.of()))))
                .isEqualTo("refus.domaine.travaux.portee-vide");
    }

    @Test
    @DisplayName("le motif français est requis et borné; l'anglais est facultatif et borné")
    void motif() {
        String long501 = "x".repeat(AnnonceDeTravaux.MOTIF_AU_PLUS + 1);
        for (String invalide : new String[] {null, "  ", long501}) {
            assertThat(cle(catchThrowable(() -> new AnnonceDeTravaux.Motif(invalide, null))))
                    .isEqualTo("refus.domaine.travaux.motif");
        }
        assertThat(cle(catchThrowable(() -> new AnnonceDeTravaux.Motif("Mise à niveau", long501))))
                .isEqualTo("refus.domaine.travaux.motif-en-anglais");
        assertThat(new AnnonceDeTravaux.Motif(" Mise à niveau ", "  ").enAnglais()).isNull();
        AnnonceDeTravaux.Motif bilingue = new AnnonceDeTravaux.Motif(" Mise à niveau ", " Upgrade ");
        assertThat(bilingue.enFrancais()).isEqualTo("Mise à niveau");
        assertThat(bilingue.enAnglais()).isEqualTo("Upgrade");
    }

    @Test
    @DisplayName("une annonce porte son environnement, sa plage, sa portée, son motif et son régime")
    void annonceComplete() {
        EnvironnementDesTravaux production = EnvironnementDesTravaux.PRODUCTION;
        PorteeDesTravaux toute = PorteeDesTravaux.deTouteLaPlateforme();
        Object[][] incompletes = {
            {null, PLAGE, toute, MOTIF, REGIME}, {production, null, toute, MOTIF, REGIME},
            {production, PLAGE, null, MOTIF, REGIME}, {production, PLAGE, toute, null, REGIME},
            {production, PLAGE, toute, MOTIF, null}};
        for (Object[] parties : incompletes) {
            assertThat(cle(catchThrowable(() -> new AnnonceDeTravaux((EnvironnementDesTravaux) parties[0],
                    (PlageDeTravaux) parties[1], (PorteeDesTravaux) parties[2], (AnnonceDeTravaux.Motif) parties[3],
                    (AnnonceDeTravaux.Regime) parties[4])))).isEqualTo("refus.domaine.travaux.annonce-incomplete");
        }
    }

    @Test
    @DisplayName("une fenêtre planifiée s'annule une fois, avant son début")
    void annulation() {
        FenetreDeTravaux fenetre = fenetre(EnvironnementDesTravaux.PRODUCTION, PLAGE, true);
        assertThat(fenetre.etat()).isEqualTo(EtatDeLaFenetre.PLANIFIEE);
        assertThat(fenetre.annulee()).isEmpty();
        assertThat(cle(catchThrowable(() -> fenetre.annuler(signature("2027-02-02T06:00")))))
                .isEqualTo("refus.domaine.travaux.deja-commencee");
        FenetreDeTravaux annulee = fenetre.annuler(signature("2027-02-01T12:00"));
        assertThat(annulee.etat()).isEqualTo(EtatDeLaFenetre.ANNULEE);
        assertThat(annulee.annulee()).contains(signature("2027-02-01T12:00"));
        assertThat(cle(catchThrowable(() -> annulee.annuler(signature("2027-02-01T13:00")))))
                .isEqualTo("refus.domaine.travaux.deja-annulee");
    }

    @Test
    @DisplayName("seule une fenêtre non annulée et exclue compte dans le calcul; annoncée tant qu'elle n'est pas finie")
    void exclusionEtAnnonce() {
        FenetreDeTravaux exclue = fenetre(EnvironnementDesTravaux.PRODUCTION, PLAGE, true);
        assertThat(exclue.estExclueDuCalcul()).isTrue();
        assertThat(fenetre(EnvironnementDesTravaux.PRODUCTION, PLAGE, false).estExclueDuCalcul()).isFalse();
        FenetreDeTravaux annulee = exclue.annuler(signature("2027-02-01T12:00"));
        assertThat(annulee.estExclueDuCalcul()).isFalse();
        assertThat(exclue.estAnnonceeA(a("2027-02-02T07:59"))).isTrue();
        assertThat(exclue.estAnnonceeA(a("2027-02-02T08:00"))).isFalse();
        assertThat(annulee.estAnnonceeA(a("2027-02-01T13:00"))).isFalse();
    }

    @Test
    @DisplayName("une fenêtre a un identifiant, une annonce et son auteur; un geste a son auteur et son instant")
    void fenetreBienFormee() {
        AnnonceDeTravaux annonce = TravauxDEssai.annonce(EnvironnementDesTravaux.PRODUCTION, PLAGE, false, true);
        assertThatThrownBy(() -> new FenetreDeTravaux(null, annonce, ANNONCE, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new FenetreDeTravaux(UUID.randomUUID(), null, ANNONCE, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new FenetreDeTravaux(UUID.randomUUID(), annonce, null, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new FenetreDeTravaux.Signature(null, Instant.EPOCH))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new FenetreDeTravaux.Signature("a", null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("un avis a un courriel, sauf celui qui constate l'absence de contact")
    void avis() {
        UUID fenetre = UUID.randomUUID();
        AvisDeTravaux.Envoi sansContact = new AvisDeTravaux.Envoi(IssueDeLAvis.SANS_CONTACT, Instant.EPOCH);
        AvisDeTravaux.Envoi remis = new AvisDeTravaux.Envoi(IssueDeLAvis.REMIS, Instant.EPOCH);
        assertThat(new AvisDeTravaux(fenetre, GASPESIE, null, NatureDeLAvis.ANNONCE, sansContact).courriel()).isNull();
        assertThat(new AvisDeTravaux(fenetre, GASPESIE, "a@b.ca", NatureDeLAvis.ANNULATION, remis).courriel())
                .isEqualTo("a@b.ca");
        assertThat(cle(catchThrowable(() -> new AvisDeTravaux(fenetre, GASPESIE, null, NatureDeLAvis.ANNONCE,
                remis)))).isEqualTo("refus.domaine.travaux.avis-sans-courriel");
        assertThat(cle(catchThrowable(() -> new AvisDeTravaux(fenetre, GASPESIE, "a@b.ca", NatureDeLAvis.ANNONCE,
                sansContact)))).isEqualTo("refus.domaine.travaux.avis-sans-courriel");
        assertThatThrownBy(() -> new AvisDeTravaux.Envoi(null, Instant.EPOCH)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AvisDeTravaux.Envoi(IssueDeLAvis.REMIS, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("un message a son destinataire, sa nature et sa fenêtre")
    void message() {
        FenetreDeTravaux fenetre = fenetre(EnvironnementDesTravaux.PRODUCTION, PLAGE, true);
        MessageDeTravaux.Destinataire destinataire = new MessageDeTravaux.Destinataire("Gaspésie", "Line", "l@a.ca");
        assertThat(new MessageDeTravaux(destinataire, NatureDeLAvis.ANNONCE, fenetre).fenetre()).isEqualTo(fenetre);
        assertThatThrownBy(() -> new MessageDeTravaux(null, NatureDeLAvis.ANNONCE, fenetre))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new MessageDeTravaux(destinataire, null, fenetre))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new MessageDeTravaux(destinataire, NatureDeLAvis.ANNONCE, null))
                .isInstanceOf(NullPointerException.class);
    }

    private static FenetreDeTravaux.Signature signature(String local) {
        return new FenetreDeTravaux.Signature("exploitation.a", a(local));
    }
}
