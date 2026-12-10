package ca.vinaitsolution.telesoin.application.analytique;

import ca.vinaitsolution.telesoin.domain.analytique.AccesParCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.AgregateurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.DepotTableauxDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.PointDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.TableauDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.ColonneAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.CompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.DepotRapportsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RapportAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.RegistreDesComptesDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.VueAnalytique;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.FonctionDEmpreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Doublures en mémoire des ports analytiques (critère 11.3, ADR-0098), partagées par les essais de la couche
 * application. Elles reprennent le contrat observable des adaptateurs : la lecture ne rend que l'établissement
 * demandé, le registre refuse un nom pris, la révocation date le compte.
 */
public final class DoublesAnalytiques {

    public static final VueAnalytique DEMANDES = new VueAnalytique("demandes", "Demandes", List.of(
            new ColonneAnalytique("etablissement", NatureDeColonne.TEXTE, "Établissement"),
            new ColonneAnalytique("etat", NatureDeColonne.TEXTE, "État"),
            new ColonneAnalytique("heures", NatureDeColonne.NOMBRE, "Délai")));
    public static final CatalogueAnalytique CATALOGUE = new CatalogueAnalytique(List.of(DEMANDES));

    /** Empreinte d'essai : déterministe et hexadécimale; l'algorithme réel est éprouvé dans l'infrastructure. */
    public static final FonctionDEmpreinte EMPREINTE = forme -> new Empreinte("%016x".formatted((long) forme.hashCode()));

    private DoublesAnalytiques() {
    }

    /** Échecs du flux en mémoire, au contrat de {@link EchecsDuFlux}; garde les clés reçues, pour l'essai. */
    public static final class Echecs implements EchecsDuFlux {
        public final Map<String, List<Instant>> parCle = new HashMap<>();

        @Override
        public void noter(String cle, Instant moment, Instant limite) {
            parCle.values().forEach(serie -> serie.removeIf(echec -> !echec.isAfter(limite)));
            parCle.computeIfAbsent(cle, inconnue -> new ArrayList<>()).add(moment);
        }

        @Override
        public List<Instant> depuis(String cle, Instant limite) {
            return parCle.getOrDefault(cle, List.of()).stream().filter(echec -> echec.isAfter(limite)).sorted().toList();
        }

        @Override
        public void effacer(String cle) {
            parCle.remove(cle);
        }
    }

    /** Une ligne par établissement et par état; garde la dernière requête et la dernière page lues. */
    public static final class Lecteur implements LecteurAnalytique {
        public RequeteAnalytique derniere;
        public PageDeLecture page;
        public IdentifiantEtablissement etablissement;

        @Override
        public CatalogueAnalytique catalogue() {
            return CATALOGUE;
        }

        @Override
        public ResultatAnalytique lire(IdentifiantEtablissement ici, RequeteAnalytique requete, PageDeLecture lue) {
            this.derniere = requete;
            this.page = lue;
            this.etablissement = ici;
            List<Cellule> ligne = requete.entetes().stream().<Cellule>map(entete -> switch (entete) {
                case "etablissement" -> new Cellule.Texte(ici.code());
                case RequeteAnalytique.COMPTE -> new Cellule.Nombre(java.math.BigDecimal.ONE);
                default -> new Cellule.Texte(entete);
            }).toList();
            return new ResultatAnalytique(requete.entetes(), List.of(ligne), false);
        }
    }

    public static final class Activations implements ActivationsAnalytiques {
        public final Map<IdentifiantEtablissement, ActivationAnalytique> parEtablissement = new HashMap<>();

        public Activations tout(IdentifiantEtablissement etablissement) {
            parEtablissement.put(etablissement, new ActivationAnalytique(true, true, true));
            return this;
        }

        @Override
        public ActivationAnalytique de(IdentifiantEtablissement etablissement) {
            return parEtablissement.getOrDefault(etablissement, new ActivationAnalytique(false, false, false));
        }
    }

    public static final class Rapports implements DepotRapportsAnalytiques {
        public final Map<UUID, RapportAnalytique> tous = new LinkedHashMap<>();

        @Override
        public void enregistrer(RapportAnalytique rapport) {
            tous.put(rapport.identifiant(), rapport);
        }

        @Override
        public Optional<RapportAnalytique> rapport(IdentifiantEtablissement etablissement, UUID identifiant) {
            return Optional.ofNullable(tous.get(identifiant)).filter(r -> r.etablissement().equals(etablissement));
        }

        @Override
        public List<RapportAnalytique> visibles(IdentifiantEtablissement etablissement, String utilisateur) {
            return tous.values().stream().filter(r -> r.etablissement().equals(etablissement))
                    .filter(r -> r.appartientA(utilisateur) || r.estPartage())
                    .sorted(Comparator.comparing(RapportAnalytique::nom)).toList();
        }

        @Override
        public boolean nomPris(IdentifiantEtablissement etablissement, String proprietaire, String nom, UUID sauf) {
            return tous.values().stream().anyMatch(r -> r.etablissement().equals(etablissement)
                    && r.appartientA(proprietaire) && r.nom().equals(nom) && !r.identifiant().equals(sauf));
        }

        @Override
        public void supprimer(IdentifiantEtablissement etablissement, UUID identifiant) {
            tous.remove(identifiant);
        }
    }

    public static final class Registre implements RegistreDesComptesDeLecture {
        public final Map<NomDeCompteDeLecture, CompteDeLecture> comptes = new LinkedHashMap<>();
        public final Map<NomDeCompteDeLecture, MotDePasseDeLecture> motsDePasse = new HashMap<>();

        @Override
        public List<CompteDeLecture> comptes() {
            return new ArrayList<>(comptes.values());
        }

        @Override
        public Optional<CompteDeLecture> compte(NomDeCompteDeLecture nom) {
            return Optional.ofNullable(comptes.get(nom));
        }

        @Override
        public boolean nomPris(NomDeCompteDeLecture nom) {
            return comptes.containsKey(nom);
        }

        @Override
        public void ouvrir(CompteDeLecture compte, MotDePasseDeLecture motDePasse) {
            comptes.put(compte.nom(), compte);
            motsDePasse.put(compte.nom(), motDePasse);
        }

        @Override
        public boolean revoquer(NomDeCompteDeLecture nom, String par, Instant le) {
            CompteDeLecture compte = comptes.get(nom);
            if (compte == null || !compte.estActif()) {
                return false;
            }
            comptes.put(nom, new CompteDeLecture(nom, compte.etablissement(), compte.accordePar(), compte.accordeLe(),
                    par, le));
            return true;
        }
    }

    /** La base telle que le flux la voit : un compte actif reconnu par son mot de passe. */
    public static final class Acces implements AccesParCompteDeLecture {
        public final Registre registre;
        public int authentifications;
        public RequeteAnalytique derniere;

        public Acces(Registre registre) {
            this.registre = registre;
        }

        @Override
        public Optional<IdentifiantEtablissement> authentifier(NomDeCompteDeLecture nom, MotDePasseDeLecture motDePasse) {
            authentifications++;
            return registre.compte(nom).filter(CompteDeLecture::estActif)
                    .filter(compte -> motDePasse.equals(registre.motsDePasse.get(nom)))
                    .map(CompteDeLecture::etablissement);
        }

        @Override
        public ResultatAnalytique lire(NomDeCompteDeLecture nom, MotDePasseDeLecture motDePasse,
                                       RequeteAnalytique requete, PageDeLecture page) {
            derniere = requete;
            return new ResultatAnalytique(requete.entetes(), List.of(), false);
        }
    }
    /** Un point par groupe donné à l'avance; garde la dernière requête et l'établissement lus (ADR-0139). */
    public static final class Agregateur implements AgregateurAnalytique {
        public final List<PointDeGraphique> points = new ArrayList<>();
        public RequeteDeGraphique derniere;
        public IdentifiantEtablissement etablissement;

        @Override
        public List<PointDeGraphique> agreger(IdentifiantEtablissement ici, RequeteDeGraphique requete) {
            this.derniere = requete;
            this.etablissement = ici;
            return points.stream().limit(requete.lignesALire()).toList();
        }
    }

    public static final class Tableaux implements DepotTableauxDeBord {
        public final Map<UUID, TableauDeBord> tous = new LinkedHashMap<>();

        @Override
        public void enregistrer(TableauDeBord tableau) {
            tous.put(tableau.identifiant(), tableau);
        }

        @Override
        public Optional<TableauDeBord> tableau(IdentifiantEtablissement etablissement, UUID identifiant) {
            return Optional.ofNullable(tous.get(identifiant)).filter(t -> t.etablissement().equals(etablissement));
        }

        @Override
        public List<TableauDeBord> visibles(IdentifiantEtablissement etablissement, String utilisateur) {
            return tous.values().stream().filter(t -> t.etablissement().equals(etablissement))
                    .filter(t -> t.appartientA(utilisateur) || t.estPartage())
                    .sorted(Comparator.comparing(TableauDeBord::nom)).toList();
        }

        @Override
        public boolean nomPris(IdentifiantEtablissement etablissement, String proprietaire, String nom, UUID sauf) {
            return tous.values().stream().anyMatch(t -> t.etablissement().equals(etablissement)
                    && t.appartientA(proprietaire) && t.nom().equals(nom) && !t.identifiant().equals(sauf));
        }

        @Override
        public void supprimer(IdentifiantEtablissement etablissement, UUID identifiant) {
            tous.remove(identifiant);
        }
    }
}
