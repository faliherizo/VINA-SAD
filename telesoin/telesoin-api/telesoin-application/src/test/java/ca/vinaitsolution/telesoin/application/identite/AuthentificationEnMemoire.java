package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.doubles.VoieDuRegistre;
import ca.vinaitsolution.telesoin.domain.identite.AccesLocalAutorise;
import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDeSecret;
import ca.vinaitsolution.telesoin.domain.identite.PolitiqueDAuthentification;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Instant;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Doublures d'essai des règles de connexion : politique réglable, inventaire des accès locaux et
 * journal des authentifications, tous en mémoire.
 */
final class AuthentificationEnMemoire {

    static final EmpreinteMotDePasse EMPREINTES = new EmpreinteMotDePasse() {
        @Override
        public String calculer(String enClair) {
            return "empreinte:" + enClair;
        }

        @Override
        public boolean correspond(String enClair, String empreinte) {
            return empreinte != null && empreinte.equals("empreinte:" + enClair);
        }
    };

    /** Calcul d'essai : le code est le numéro de pas. */
    static final CalculTotp CALCUL = (secret, pas) -> "C" + pas;

    static final GenerateurDeSecret GENERATEUR = new GenerateurDeSecret() {
        private int rang;

        @Override
        public String secretTotp() {
            return "JBSWY3DPEHPK3PXP";
        }

        @Override
        public String codeDeSecours() {
            return "SECOURS-" + rang++;
        }
    };

    static String codeDe(Instant instant, long decalage) {
        return "C" + (instant.getEpochSecond() / CalculTotp.SECONDES_PAR_PAS + decalage);
    }

    /** Un second facteur actif, confirmé au pas précédent pour que le pas courant reste utilisable. */
    static SecondFacteur facteurActif(String compte, Instant maintenant) {
        SecondFacteur facteur = SecondFacteur.amorcer(compte, "JBSWY3DPEHPK3PXP");
        facteur.confirmer(codeDe(maintenant, -1), CALCUL, GENERATEUR, EMPREINTES, maintenant);
        return facteur;
    }

    PolitiqueDAuthentification politique = PolitiqueDAuthentification.PAR_DEFAUT;
    final Comptes comptes = new Comptes();
    final Etablissements etablissements = new Etablissements();
    final Facteurs facteurs = new Facteurs();
    final AccesLocaux accesLocaux = new AccesLocaux();
    final Journal journal = new Journal();
    boolean secondFacteurImpose = true;

    OuvrirUneSession.Encadrement encadrement(Clock horloge) {
        return new OuvrirUneSession.Encadrement(new ReglesDeConnexion(etablissement -> politique, accesLocaux,
                secondFacteurImpose), journal, horloge);
    }

    OuvrirUneSession ouvrirUneSession(Clock horloge) {
        return new OuvrirUneSession(facteurs, CALCUL, comptes, etablissements, EMPREINTES, encadrement(horloge));
    }

    static final class Comptes implements DepotComptes {
        final Map<String, CompteUtilisateur> contenu = new TreeMap<>();

        @Override
        public Optional<CompteUtilisateur> parIdentifiantDeConnexion(String identifiant) {
            return Optional.ofNullable(contenu.get(identifiant == null ? "" : identifiant.toLowerCase()));
        }

        @Override
        public List<CompteUtilisateur> deLEtablissement(ContexteAutorisation contexte,
                                                        IdentifiantEtablissement etablissement) {
            return List.copyOf(contenu.values());
        }

        @Override
        public void enregistrer(CompteUtilisateur compte) {
            contenu.put(compte.identifiant(), compte);
        }
    }

    static final class Etablissements implements DepotEtablissements {
        final Map<String, Etablissement> contenu = new TreeMap<>();

        @Override
        public Optional<Etablissement> parIdentifiant(IdentifiantEtablissement identifiant) {
            return Optional.ofNullable(contenu.get(identifiant.code()));
        }

        @Override
        public List<Etablissement> tous() {
            return List.copyOf(contenu.values());
        }

        @Override
        public void enregistrer(Etablissement etablissement) {
            contenu.put(etablissement.identifiant().code(), etablissement);
        }
    }

    static final class Facteurs implements DepotSecondsFacteurs {
        final Map<String, SecondFacteur> contenu = new TreeMap<>();

        @Override
        public Optional<SecondFacteur> parCompte(String identifiantCompte) {
            return Optional.ofNullable(contenu.get(identifiantCompte));
        }

        @Override
        public void enregistrer(SecondFacteur facteur) {
            contenu.put(facteur.identifiantCompte(), facteur);
        }

        @Override
        public void retirer(String identifiantCompte) {
            contenu.remove(identifiantCompte);
        }
    }

    static final class AccesLocaux implements DepotAccesLocaux {
        final Map<String, AccesLocalAutorise> parCle = new TreeMap<>();

        private static String cle(IdentifiantEtablissement etablissement, String compte) {
            return etablissement.code() + "/" + compte;
        }

        @Override
        public Optional<AccesLocalAutorise> de(IdentifiantEtablissement etablissement, String compte) {
            return Optional.ofNullable(parCle.get(cle(etablissement, compte)));
        }

        @Override
        public List<AccesLocalAutorise> deLEtablissement(IdentifiantEtablissement etablissement) {
            return parCle.values().stream().filter(acces -> acces.etablissement().equals(etablissement)).toList();
        }

        @Override
        public void enregistrer(AccesLocalAutorise acces) {
            parCle.put(cle(acces.etablissement(), acces.compte()), acces);
        }

        @Override
        public void retirer(IdentifiantEtablissement etablissement, String compte, String retirePar,
                            Instant retireLe) {
            parCle.remove(cle(etablissement, compte));
        }
    }

    /** Chaque ligne : « REFUS|etablissement|compte|motif » ou « REUSSITE|… ». */
    static final class Journal implements JournalDesAuthentifications {
        final List<String> lignes = new ArrayList<>();

        @Override
        public void refus(IdentifiantEtablissement etablissement, String compte, String motif) {
            lignes.add("REFUS|" + etablissement.code() + "|" + compte + "|" + motif);
        }

        @Override
        public void reussite(IdentifiantEtablissement etablissement, String compte, String voie) {
            lignes.add("REUSSITE|" + etablissement.code() + "|" + compte + "|" + voie);
        }

        @Override
        public void compteInconnu(String identifiantSaisi, String voie, String motif) {
            lignes.add("INCONNU|" + identifiantSaisi + "|" + VoieDuRegistre.admise(voie));
        }

        @Override
        public void verrouillage(IdentifiantEtablissement etablissement, String compte, String motif) {
            lignes.add("VERROUILLAGE|" + etablissement.code() + "|" + compte + "|" + motif);
        }

        @Override
        public void fermeture(IdentifiantEtablissement etablissement, String compte, String cause) {
            lignes.add("FERMETURE|" + etablissement.code() + "|" + compte + "|" + cause);
        }

        boolean contient(String fragment) {
            return lignes.stream().anyMatch(ligne -> ligne.contains(fragment));
        }
    }
}
