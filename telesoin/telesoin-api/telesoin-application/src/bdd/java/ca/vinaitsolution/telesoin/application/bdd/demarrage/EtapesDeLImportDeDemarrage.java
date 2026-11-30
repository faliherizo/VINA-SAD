package ca.vinaitsolution.telesoin.application.bdd.demarrage;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.demarrage.ImporterLesDonneesDeDemarrage;
import ca.vinaitsolution.telesoin.application.demarrage.ProtocolesPublies;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.conservation.DossiersEnLectureSeule;
import ca.vinaitsolution.telesoin.domain.demarrage.DepotRapportsDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.EcritureAtomique;
import ca.vinaitsolution.telesoin.domain.demarrage.FichierDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.IssueDeLigne;
import ca.vinaitsolution.telesoin.domain.demarrage.IssueDuSuivi;
import ca.vinaitsolution.telesoin.domain.demarrage.RapportDeDemarrage;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.ParametreSuivi;
import ca.vinaitsolution.telesoin.domain.protocole.VersionPubliee;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Étapes de « L'importation initiale des dossiers de démarrage » (US-501, CE-01 à CE-06), sur doubles en mémoire. */
public class EtapesDeLImportDeDemarrage {

    /** Les versions publiées au dépôt en mémoire, vues par le port de l'import. */
    private static ProtocolesPublies publiees(DepotsEnMemoire.RedactionProtocoles protocoles) {
        return (contexte, code, version) -> protocoles.version(contexte, code, version).isPresent();
    }


    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-26T15:00:00Z");
    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("admin.demarrage", ICI,
            Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION));
    private static final ContexteAutorisation INSCRIPTION = new ContexteAutorisation("agent.inscription", ICI,
            Set.of(), Set.of(Role.ROLE_TS_INSCRIPTION));

    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final DepotsEnMemoire.Episodes suivis = new DepotsEnMemoire.Episodes();
    private final DepotsEnMemoire.RedactionProtocoles protocoles = new DepotsEnMemoire.RedactionProtocoles();
    private final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    private final List<RapportDeDemarrage> conserves = new ArrayList<>();
    private final Map<String, IdentifiantEquipe> equipes = new HashMap<>();
    private final ImporterLesDonneesDeDemarrage cas = new ImporterLesDonneesDeDemarrage(
            new ImporterLesDonneesDeDemarrage.Registres(usagers, suivis, DossiersEnLectureSeule.AUCUN),
            new ImporterLesDonneesDeDemarrage.Referentiels(publiees(protocoles), organisation, contexte -> true),
            new ImporterLesDonneesDeDemarrage.Ecriture(new Rapports(), new Directe(), UUID::randomUUID),
            etablissement -> Clock.fixed(MAINTENANT, ZoneId.of("America/Toronto")));

    private FichierDeDemarrage fichier;
    private RapportDeDemarrage rapport;
    private RuntimeException refus;

    /** Les rapports conservés, en mémoire. */
    private final class Rapports implements DepotRapportsDeDemarrage {
        @Override
        public void enregistrer(RapportDeDemarrage rapport) {
            conserves.add(rapport);
        }

        @Override
        public List<Resume> recents(ContexteAutorisation contexte, int limite) {
            return List.of();
        }

        @Override
        public Optional<RapportDeDemarrage> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.empty();
        }
    }

    /** Une transaction sans base : les doubles écrivent directement. */
    private static final class Directe implements EcritureAtomique {
        @Override
        public <T> T executer(Supplier<T> travail) {
            return travail.get();
        }
    }

    @Etantdonné("le protocole {string} publié en version {int}")
    public void protocole(String code, int version) {
        protocoles.publier(new VersionPubliee(code, version, ICI, code, List.of(new ParametreSuivi(Parametre.POIDS,
                Duration.ofHours(24), Duration.ofHours(2), null)), List.of(), List.of(), MAINTENANT, "pilotage"));
    }

    @Etantdonné("l'équipe active {string}")
    public void equipe(String libelle) {
        IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
        organisation.enregistrerEquipe(Equipe.constituer(equipe, ICI, "CLSC-NORD", libelle, Set.of("inf.tremblay")));
        equipes.put(libelle, equipe);
    }

    @Etantdonné("le fichier de démarrage suivant :")
    public void fichier(DataTable tableau) {
        List<FichierDeDemarrage.Ligne> lignes = new ArrayList<>();
        int numero = 2;
        for (Map<String, String> ligne : tableau.asMaps()) {
            Map<String, String> champs = new LinkedHashMap<>();
            ligne.forEach((colonne, valeur) -> champs.put(colonne, valeur == null ? "" : valeur));
            champs.computeIfPresent("equipe", (colonne, libelle) -> equipes.containsKey(libelle)
                    ? equipes.get(libelle).toString() : libelle);
            lignes.add(new FichierDeDemarrage.Ligne(numero++, champs));
        }
        fichier = new FichierDeDemarrage("demarrage.csv", "empreinte", lignes);
    }

    @Etantdonné("la fiche {string} au nom de {string} au registre")
    public void fiche(String nam, String nom) {
        usagers.enregistrer(Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(nam), nom, "Louise",
                LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "inscription"));
    }

    @Etantdonné("l'administration a exécuté le fichier")
    public void dejaExecute() {
        executer();
    }

    @Quand("l'administration exécute le fichier")
    public void executer() {
        rapport = cas.executer(ADMINISTRATION, fichier);
    }

    @Quand("l'administration simule le fichier")
    public void simuler() {
        rapport = cas.simuler(ADMINISTRATION, fichier);
    }

    @Quand("une personne de l'inscription simule le fichier")
    public void simulerSansPermission() {
        try {
            cas.simuler(INSCRIPTION, fichier);
        } catch (AccesRefuse refuse) {
            refus = refuse;
        }
    }

    @Alors("le rapport compte {int} nouvelles fiches, {int} retrouvées, {int} à trancher, {int} refusées et {int} "
            + "suivis ouverts")
    public void comptes(int nouveaux, int existants, int aTrancher, int refusees, int ouverts) {
        RapportDeDemarrage.Comptes comptes = rapport.comptes();
        assertThat(List.of(comptes.nouveaux(), comptes.existants(), comptes.aTrancher(), comptes.refusees(),
                comptes.suivisOuverts())).containsExactly(nouveaux, existants, aTrancher, refusees, ouverts);
    }

    @Alors("la ligne {int} du fichier est refusée parce que {string}")
    public void refusee(int numero, String raison) {
        RapportDeDemarrage.Ligne ligne = ligne(numero);
        assertThat(ligne.issue()).isEqualTo(IssueDeLigne.REFUSEE);
        assertThat(ligne.raison()).contains(raison);
    }

    @Alors("la ligne {int} a un suivi déjà ouvert")
    public void dejaOuvert(int numero) {
        assertThat(ligne(numero).suivi()).isEqualTo(IssueDuSuivi.DEJA_OUVERT);
    }

    @Alors("la ligne {int} est à trancher, l'écart portant sur {string}")
    public void aTrancher(int numero, String champ) {
        RapportDeDemarrage.Ligne ligne = ligne(numero);
        assertThat(ligne.issue()).isEqualTo(IssueDeLigne.A_TRANCHER);
        assertThat(ligne.ecarts()).containsExactly(champ);
    }

    @Alors("la fiche {string} porte toujours le nom {string}")
    public void nomInchange(String nam, String nom) {
        assertThat(usagers.parNam(ADMINISTRATION, new NumeroAssuranceMaladie(nam))).hasValueSatisfying(usager ->
                assertThat(usager.nom()).isEqualTo(nom));
    }

    @Alors("le registre compte {int} fiches et {int} suivis")
    public void registre(int fiches, int ouverts) {
        assertThat(usagers.contenu).hasSize(fiches);
        assertThat(suivis.contenu).hasSize(ouverts);
    }

    @Alors("aucun rapport n'est conservé")
    public void aucunRapport() {
        assertThat(conserves).isEmpty();
    }

    @Alors("{int} rapport est conservé")
    public void rapportsConserves(int nombre) {
        assertThat(conserves).hasSize(nombre);
    }

    @Alors("l'import lui est refusé")
    public void accesRefuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    private RapportDeDemarrage.Ligne ligne(int numero) {
        return rapport.lignes().stream().filter(ligne -> ligne.numero() == numero).findFirst().orElseThrow();
    }
}
