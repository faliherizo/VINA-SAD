package ca.vinaitsolution.telesoin.application.partenaire;

import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.ICI;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.JULIE;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.SUD;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.coteEnEquipe;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.duPartenaire;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.intervenante;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.pilote;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.partenaire.ConsulterLHistoriqueDesEchanges.VueEchange;
import ca.vinaitsolution.telesoin.application.partenaire.ConsulterLHistoriqueDesEchanges.VueHistoriqueDesEchanges;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.demande.CommentaireDOrientation;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.Destinataire;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.StatutDOrientation;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires.PieceDecrite;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Addenda 2, Q21 (US-599, critères 8.2 et 8.4) : l'historique des échanges avec les partenaires se lit depuis la
 * demande par l'établissement, selon la portée d'équipe, et depuis une orientation reçue par le partenaire, borné à ses
 * échanges; sans consentement, chaque échange reste, son contenu caché.
 */
@DisplayName("US-599 — historique des échanges avec les partenaires, par demande")
class HistoriqueDesEchangesApplicationTest {

    private static final UUID ORDONNANCE = new UUID(0x0D, 1);
    private static final byte[] PDF = "%PDF-1.7 rapport".getBytes(StandardCharsets.UTF_8);

    private MondeDesPartenaires monde;
    private ConsulterLHistoriqueDesEchanges historique;
    private final List<PartageDePiece> partages = new ArrayList<>();
    private final List<PieceDeposeeParLePartenaire> depots = new ArrayList<>();
    private UUID eesad;
    private DemandeDeService demande;
    private OrientationDeDemande orientation;

    @BeforeEach
    void preparer() {
        monde = new MondeDesPartenaires();
        historique = new ConsulterLHistoriqueDesEchanges(monde.sources, partagesEnMemoire(), depotsEnMemoire(),
                piecesDuDossier());
        monde.comptes.avec(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture("inf.gagnon", null, ICI,
                "Gagnon, Isabelle", Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), monde.maintenant()));
        eesad = monde.partenaireAvecEntente("EÉSAD des Monts", "EESAD");
        monde.rattacher(eesad, JULIE);
        demande = monde.demande(monde.louise, null);
        orientation = monde.orienter(demande, eesad);
    }

    /** Orientation, commentaires des deux côtés, acceptation, messages, pièce partagée et déposée, fin du mandat. */
    private Mandat echangerJusquALaFin() {
        monde.avancer(Duration.ofMinutes(10));
        monde.portail.commenter(duPartenaire(JULIE), orientation.identifiant().toString(), "Quels jours?");
        monde.avancer(Duration.ofMinutes(10));
        monde.orientations.commenter(new CommentaireDOrientation(new UUID(0xC0, 1), orientation.identifiant(),
                "inf.gagnon", monde.maintenant(), "Mardi et vendredi"));
        monde.avancer(Duration.ofMinutes(10));
        monde.portail.repondre(duPartenaire(JULIE), orientation.identifiant().toString(), "ACCEPTEE", null);
        Mandat mandat = monde.mandats.duPartenaire(intervenante(), eesad).getFirst();
        monde.avancer(Duration.ofMinutes(10));
        monde.suivi.ecrire(intervenante(), mandat.identifiant().toString(), "Premier bain mardi");
        monde.avancer(Duration.ofMinutes(10));
        partages.add(new PartageDePiece(new UUID(0xA1, 1), ICI, mandat.identifiant(), eesad, monde.louise,
                ORDONNANCE, "inf.gagnon", monde.maintenant(), Optional.empty()));
        monde.avancer(Duration.ofMinutes(10));
        monde.portail.ecrire(duPartenaire(JULIE), mandat.identifiant().toString(), "Bien reçu");
        monde.avancer(Duration.ofMinutes(10));
        depots.add(PieceDeposeeParLePartenaire.deposer(new UUID(0xA2, 1), mandat,
                PieceDeposeeParLePartenaire.Fichier.recu("Rapport de visite", "r.pdf", "application/pdf", PDF),
                new Analyse(EtatDAnalyse.SAIN, null), new PieceDeposeeParLePartenaire.Trace(JULIE, monde.maintenant())));
        monde.avancer(Duration.ofMinutes(10));
        monde.suivi.terminer(intervenante(), mandat.identifiant().toString(), "Service terminé");
        return mandat;
    }

    @Test
    @DisplayName("depuis la demande : une seule chronologie, qui (personne et organisation), quand, quoi")
    void deLaDemande() {
        Mandat mandat = echangerJusquALaFin();

        VueHistoriqueDesEchanges vue = historique.deLaDemande(intervenante(), demande.identifiant().toString());

        assertThat(vue.demande()).isEqualTo(demande.identifiant().toString());
        assertThat(vue.contenuRetenu()).isFalse();
        assertThat(vue.echanges()).extracting(VueEchange::nature).containsExactly("ORIENTATION_PROPOSEE",
                "COMMENTAIRE", "COMMENTAIRE", "ORIENTATION_ACCEPTEE", "MESSAGE", "PIECE_PARTAGEE", "MESSAGE",
                "PIECE_DEPOSEE", "MANDAT_TERMINE");
        assertThat(vue.echanges()).extracting(VueEchange::cote).containsExactly("ETABLISSEMENT", "PARTENAIRE",
                "ETABLISSEMENT", "PARTENAIRE", "ETABLISSEMENT", "ETABLISSEMENT", "PARTENAIRE", "PARTENAIRE",
                "ETABLISSEMENT");
        assertThat(vue.echanges()).extracting(VueEchange::contenu).containsExactly("Aide au bain par l'EÉSAD",
                "Quels jours?", "Mardi et vendredi", null, "Premier bain mardi", "Ordonnance de pansements",
                "Bien reçu", "Rapport de visite", "Service terminé");
        VueEchange propose = vue.echanges().getFirst();
        assertThat(propose.auteur()).isEqualTo("inf.gagnon");
        assertThat(propose.personne()).isEqualTo("Gagnon, Isabelle");
        assertThat(propose.organisation()).isEqualTo("Soutien à domicile Nord");
        assertThat(propose.mandat()).isNull();
        assertThat(propose.le()).isBefore(vue.echanges().get(1).le());
        VueEchange accepte = vue.echanges().get(3);
        assertThat(accepte.auteur()).isEqualTo(JULIE);
        assertThat(accepte.personne()).isEqualTo(JULIE);
        assertThat(accepte.organisation()).isEqualTo("EÉSAD des Monts");
        assertThat(vue.echanges().getLast().mandat()).isEqualTo(mandat.identifiant().toString());
    }

    @Test
    @DisplayName("les orientations vers une équipe n'y sont pas; refus et retrait y sont, de leur côté")
    void refusEtRetrait() {
        monde.orientations.proposer(OrientationDeDemande.proposer(new UUID(0x0E, 99), demande,
                new Destinataire.Equipe(SUD), "Relève à l'équipe Sud",
                new OrientationDeDemande.Proposition("inf.gagnon", monde.maintenant())));
        UUID inconnu = new UUID(0x99, 1);
        OrientationDeDemande refusee = monde.orienter(demande, inconnu);
        monde.avancer(Duration.ofMinutes(5));
        monde.orientations.repondre(refusee.repondre(new OrientationDeDemande.Reponse(StatutDOrientation.REFUSEE,
                "autre.paul", monde.maintenant(), "Pas de place")));
        monde.avancer(Duration.ofMinutes(5));
        monde.orientations.repondre(orientation.repondre(new OrientationDeDemande.Reponse(StatutDOrientation.RETIREE,
                "inf.gagnon", monde.maintenant(), "Usager hospitalisé")));

        List<VueEchange> lignes = historique.deLaDemande(intervenante(), demande.identifiant().toString()).echanges();

        assertThat(lignes).extracting(VueEchange::nature).containsExactly("ORIENTATION_PROPOSEE",
                "ORIENTATION_PROPOSEE", "ORIENTATION_REFUSEE", "ORIENTATION_RETIREE");
        assertThat(lignes.get(2).organisation()).isEqualTo(ConsulterLHistoriqueDesEchanges.PARTENAIRE_RETIRE);
        assertThat(lignes.get(2).cote()).isEqualTo("PARTENAIRE");
        assertThat(lignes.get(2).contenu()).isEqualTo("Pas de place");
        assertThat(lignes.get(3).cote()).isEqualTo("ETABLISSEMENT");
        assertThat(lignes.get(3).contenu()).isEqualTo("Usager hospitalisé");
    }

    @Test
    @DisplayName("portée d'équipe : l'équipe Sud ne lit pas les échanges que suit l'équipe Nord")
    void porteeDEquipe() {
        echangerJusquALaFin();

        assertThat(historique.deLaDemande(coteEnEquipe(), demande.identifiant().toString()).echanges()).isEmpty();
        assertThat(historique.deLaDemande(pilote(), demande.identifiant().toString()).echanges()).hasSize(9);
    }

    @Test
    @DisplayName("sans consentement au partage, chaque échange reste daté et imputé, son contenu caché")
    void sansConsentement() {
        echangerJusquALaFin();
        monde.consentementsEnVigueur = ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai
                .refuse(ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement.PARTENAIRES,
                        monde.louise);

        VueHistoriqueDesEchanges etablissement = historique.deLaDemande(intervenante(),
                demande.identifiant().toString());
        VueHistoriqueDesEchanges portail = historique.auPortail(duPartenaire(JULIE),
                orientation.identifiant().toString());

        assertThat(etablissement.contenuRetenu()).isTrue();
        assertThat(etablissement.echanges()).hasSize(9).allSatisfy(ligne -> assertThat(ligne.contenu()).isNull());
        assertThat(portail.contenuRetenu()).isTrue();
        assertThat(portail.echanges()).hasSize(9).allSatisfy(ligne -> assertThat(ligne.contenu()).isNull());
    }

    @Test
    @DisplayName("au portail : bornée au partenaire de la personne et aux fonctions que son type ouvre")
    void auPortail() {
        echangerJusquALaFin();
        UUID autre = monde.partenaireAvecEntente("RPA du Havre", "RPA");
        monde.rattacher(autre, "rpa.paul");
        OrientationDeDemande versLAutre = monde.orienter(demande, autre);

        VueHistoriqueDesEchanges vue = historique.auPortail(duPartenaire(JULIE), orientation.identifiant().toString());

        assertThat(vue.demande()).isEqualTo(demande.identifiant().toString());
        assertThat(vue.echanges()).hasSize(9);
        assertThat(historique.deLaDemande(intervenante(), demande.identifiant().toString()).echanges()).hasSize(10);
        assertThat(historique.auPortail(duPartenaire("rpa.paul"), versLAutre.identifiant().toString()).echanges())
                .extracting(VueEchange::nature).containsExactly("ORIENTATION_PROPOSEE");
        assertThatThrownBy(() -> historique.auPortail(duPartenaire("rpa.paul"), orientation.identifiant().toString()))
                .isInstanceOf(RessourceIntrouvable.class);

        monde.regler("EESAD", MondeDesPartenaires.reglesOuvertes(EnumSet.of(FonctionDuPortail.MESSAGES)));
        assertThat(historique.auPortail(duPartenaire(JULIE), orientation.identifiant().toString()).echanges())
                .extracting(VueEchange::nature).containsExactly("MESSAGE", "MESSAGE", "MANDAT_TERMINE");
    }

    @Test
    @DisplayName("refus par défaut : sans permission, demande ou orientation hors de portée « introuvable »")
    void refus() {
        String id = demande.identifiant().toString();
        ContexteAutorisation sansDroit = new ContexteAutorisation("x", ICI, Set.of(), Set.of(), Set.of());

        assertThatThrownBy(() -> historique.deLaDemande(sansDroit, id)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> historique.auPortail(intervenante(), orientation.identifiant().toString()))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> historique.deLaDemande(intervenante(), new UUID(1, 2).toString()))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> historique.deLaDemande(intervenante(), "pas-un-identifiant"))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> historique.auPortail(duPartenaire(JULIE), new UUID(1, 3).toString()))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> historique.deLaDemande(new ContexteAutorisation("inf.gagnon",
                MondeDesPartenaires.VOISIN, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT),
                Set.copyOf(MondeDesPartenaires.INTERNES)), id)).isInstanceOf(RessourceIntrouvable.class);
    }

    private DepotPartagesDePieces partagesEnMemoire() {
        return new DepotPartagesDePieces() {
            @Override
            public void ajouter(PartageDePiece partage) {
                partages.add(partage);
            }

            @Override
            public void retirer(PartageDePiece retire) {
                partages.replaceAll(un -> un.identifiant().equals(retire.identifiant()) ? retire : un);
            }

            @Override
            public Optional<PartageDePiece> partage(ContexteAutorisation contexte, UUID identifiant) {
                return partages.stream().filter(un -> un.identifiant().equals(identifiant)).findFirst();
            }

            @Override
            public List<PartageDePiece> desMandats(ContexteAutorisation contexte, Collection<UUID> mandats) {
                return partages.stream().filter(un -> mandats.contains(un.mandat())).toList();
            }
        };
    }

    private DepotPiecesDeposees depotsEnMemoire() {
        return new DepotPiecesDeposees() {
            @Override
            public void ajouter(PieceDeposeeParLePartenaire depot) {
                depots.add(depot);
            }

            @Override
            public void decider(PieceDeposeeParLePartenaire decide) {
                depots.replaceAll(un -> un.identifiant().equals(decide.identifiant()) ? decide : un);
            }

            @Override
            public Optional<PieceDeposeeParLePartenaire> depot(ContexteAutorisation contexte, UUID identifiant) {
                return depots.stream().filter(un -> un.identifiant().equals(identifiant)).findFirst();
            }

            @Override
            public List<PieceDeposeeParLePartenaire> desMandats(ContexteAutorisation contexte,
                                                                Collection<UUID> mandats) {
                return depots.stream().filter(un -> mandats.contains(un.mandat())).toList();
            }
        };
    }

    private static PiecesPourLesPartenaires piecesDuDossier() {
        PieceDecrite ordonnance = new PieceDecrite(ORDONNANCE, "Ordonnance de pansements",
                MondeDesPartenaires.CATEGORIE_VISIBLE, "Ordonnance", "ordonnance.pdf", false);
        return new PiecesPourLesPartenaires() {
            @Override
            public List<PieceDecrite> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
                return List.of(ordonnance);
            }

            @Override
            public Optional<PieceDecrite> piece(ContexteAutorisation contexte, IdentifiantUsager usager, UUID piece) {
                return Optional.of(ordonnance).filter(une -> une.piece().equals(piece));
            }

            @Override
            public Contenu contenu(ContexteAutorisation contexte, IdentifiantUsager usager, UUID piece) {
                return new Contenu("ordonnance.pdf", "application/pdf", PDF);
            }
        };
    }
}
