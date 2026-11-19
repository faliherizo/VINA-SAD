package ca.vinaitsolution.telesoin.application.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.application.plateforme.ConsulterLesNouveautes;
import ca.vinaitsolution.telesoin.application.plateforme.DepotNotesDeVersionEnMemoire;
import ca.vinaitsolution.telesoin.application.plateforme.RedigerLesNotesDeVersion;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.EtatDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersionInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeLApplication;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Publier une note de version avant la mise à jour » (lot TI 16, CE-01 à CE-04), sur un
 * dépôt en mémoire et l'horloge fixe de la plateforme (America/Toronto).
 */
public class EtapesDeLaPublicationDesNotesDeVersion {

    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final ContexteAutorisation EXPLOITATION = new ContexteAutorisation("exploitation.a",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of(Role.ROLE_TS_SUPER_ADMIN));
    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("admin.cn",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION));

    private final DepotNotesDeVersionEnMemoire depot = new DepotNotesDeVersionEnMemoire();
    private Clock calendrier;
    private RedigerLesNotesDeVersion rediger;
    private ConsulterLesNouveautes nouveautes;
    private UUID note;
    private Throwable refus;

    @Etantdonné("le calendrier de la plateforme au {string}")
    public void calendrier(String jour) {
        calendrier = Clock.fixed(LocalDate.parse(jour).atTime(10, 0).atZone(FUSEAU).toInstant(), FUSEAU);
        rediger = new RedigerLesNotesDeVersion(depot, calendrier, UUID::randomUUID);
        nouveautes = new ConsulterLesNouveautes(() -> new VersionDeLApplication("2.3.0", Optional.empty(),
                Optional.empty()), List::of, depot, calendrier);
    }

    @Etantdonné("la note de version {string} rédigée par l'exploitation, parue le {string} et en vigueur le {string}")
    public void redigee(String numero, String parution, String effet) {
        note = rediger.rediger(EXPLOITATION, new RedigerLesNotesDeVersion.Redaction(numero, "Version " + numero,
                LocalDate.parse(parution), LocalDate.parse(effet), List.of(new RedigerLesNotesDeVersion.ElementSaisi(
                RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, "Export des données en JSON Lines"))))
                .identifiant();
    }

    @Quand("l'exploitation publie la note {string}")
    public void publier(String numero) {
        rediger.publier(EXPLOITATION, note);
    }

    @Quand("l'administration d'un établissement publie la note {string}")
    public void publierSansDroit(String numero) {
        refus = catchThrowable(() -> rediger.publier(ADMINISTRATION, note));
    }

    @Quand("l'exploitation rédige une seconde note {string}")
    public void seconde(String numero) {
        refus = catchThrowable(() -> rediger.rediger(EXPLOITATION, new RedigerLesNotesDeVersion.Redaction(numero,
                "Doublon", LocalDate.parse("2026-11-26"), LocalDate.parse("2026-12-09"), List.of())));
    }

    @Alors("les nouveautés montrent la note {string}, à venir")
    public void montree(String numero) {
        List<NoteDeVersion> annonces = nouveautes.executer().annonces();
        assertThat(annonces).singleElement().satisfies(annonce -> {
            assertThat(annonce.contenu().numeroDeVersion()).isEqualTo(numero);
            assertThat(annonce.etat()).isEqualTo(EtatDeLaNote.PUBLIEE);
            assertThat(annonce.estEnVigueurLe(nouveautes.aujourdHui())).isFalse();
        });
    }

    @Alors("les nouveautés ne montrent aucune note de version")
    public void aucune() {
        assertThat(nouveautes.executer().annonces()).isEmpty();
    }

    @Alors("la publication est refusée faute de droit")
    public void accesRefuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("la rédaction de la note est refusée")
    public void redactionRefusee() {
        assertThat(refus).isInstanceOf(NoteDeVersionInvalide.class);
    }
}
