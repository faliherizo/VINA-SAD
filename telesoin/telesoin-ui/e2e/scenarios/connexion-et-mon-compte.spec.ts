import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { DONNEES, simulerLApi } from '../librairie/api-simulee';
import { seConnecter, seDeconnecter } from '../librairie/connexion';
import { verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';
import { simulerLeTempsReel } from '../librairie/temps-reel-simule';

/**
 * Connexion, espace personnel, messagerie et appel — de bout en bout.
 *
 * <p>Ces scénarios éprouvent la chaîne que l'application ne possédait pas : elle démarrait sur une
 * identité d'infirmière que personne n'avait choisie, et un appel entrant n'arrivait nulle part.
 * Les deux défauts se ressemblent : <strong>ils ne produisent aucune erreur</strong>. Le premier
 * donne une application qui marche pour la mauvaise personne, le second un téléphone qui ne sonne
 * pas. Seul un parcours complet les voit.
 */

const USAGER = '11111111-1111-4111-8111-111111111111';

/** Ce que le serveur rend d'une session ouverte, tel que l'interface l'attend. */
const SESSION_INTERVENANTE = {
  identifiant: 'inf.tremblay',
  nomAffichage: 'Julie Tremblay, infirmière',
  etablissement: 'SQ-CN',
  nomEtablissement: 'Santé Québec Capitale-Nationale',
  roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION'],
  motDePasseAChanger: false,
};

const SESSION_USAGERE = {
  identifiant: USAGER,
  nomAffichage: 'Louise Tremblay',
  etablissement: 'SQ-CN',
  nomEtablissement: 'Santé Québec Capitale-Nationale',
  roles: ['ROLE_TS_USAGER'],
  motDePasseAChanger: false,
};

test.describe('Fin de session', () => {
  test('un rechargement après expiration conduit à la connexion, non à l’application', async ({
    page,
  }) => {
    /*
     * Le geste exact que fait une personne au retour du dîner : la session a expiré, elle
     * actualise. L'application rouvrait comme si de rien n'était — la garde se fiait au stockage
     * local — puis chaque écran répondait « Accès refusé ». Le défaut ne se voyait pas en essai,
     * parce que le double d'essai refusait *toujours* la sonde de session, ce qui avait fait
     * inscrire dans le code un repli permissif taillé pour lui.
     */
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/tableau-bord');
    await expect(page.getByRole('heading', { name: /Alertes|Ma journée|Tableau de bord/ }).first())
      .toBeVisible();

    // La session prend fin côté serveur, sans que le navigateur en sache rien.
    await page.route('**/api/session', async (route) => {
      await route.fulfill({ status: 401, json: { detail: 'Aucune session.' } });
    });
    await page.reload();

    await expect(page).toHaveURL(/\/connexion/);
  });

  test('ne laisse derrière elle aucune identité dans le navigateur', async ({ page }) => {
    // La garder ferait réapparaître l'application au rechargement suivant, et le va-et-vient
    // serait plus déroutant que la déconnexion elle-même.
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/tableau-bord');

    await page.route('**/api/session', async (route) => {
      await route.fulfill({ status: 401, json: { detail: 'Aucune session.' } });
    });
    await page.reload();
    await expect(page).toHaveURL(/\/connexion/);

    expect(await page.evaluate(() => window.sessionStorage.getItem('telesoin.session'))).toBeNull();
  });

  test('tant que la session vit, un rechargement ne déconnecte pas', async ({ page }) => {
    // Le contrôle du contrôle : une règle d'expiration trop zélée déconnecterait à chaque
    // rechargement, ce qui serait pire que le défaut qu'elle corrige.
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/tableau-bord');

    await page.reload();

    await expect(page).not.toHaveURL(/\/connexion/);
  });
});

test.describe('Connexion', () => {
  test('conduit à la connexion quand aucune session n’est ouverte', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page);
    await page.goto('/tableau-bord');

    // Retomber sur un compte par défaut masquait l'absence de connexion — et rendait indétectable
    // le fait qu'il n'y en avait pas.
    await expect(page).toHaveURL(/\/connexion/);
    await expect(page.getByRole('heading', { name: 'VINA TÉLÉSOIN' })).toBeVisible();
  });

  test('demande un identifiant et un mot de passe', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page);
    await page.goto('/connexion');

    // Le choix de profil sans mot de passe laissait l'appelant déclarer son établissement : le
    // cloisonnement était rigoureux en base et ouvert à la porte.
    await expect(page.getByLabel('Identifiant')).toBeVisible();
    await expect(page.locator('input[type="password"]')).toHaveCount(1);
    await expect(page.getByRole('button', { name: 'Se connecter' })).toBeDisabled();
  });

  test('ouvre la session et conduit l’intervenante à son accueil', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page, { session: SESSION_INTERVENANTE });
    await page.goto('/connexion');

    await page.getByLabel('Identifiant').fill('inf.tremblay');
    await page.locator('input[type="password"]').fill('Telesoin2026!');
    await page.getByRole('button', { name: 'Se connecter' }).click();

    await expect(page).toHaveURL(/\/(accueil|tableau-bord)/);
  });

  test('conduit l’usager directement dans son espace', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page, { monCompte: DONNEES.monCompteUsager, session: SESSION_USAGERE });
    await page.goto('/connexion');

    await page.getByLabel('Identifiant').fill('louise.tremblay');
    await page.locator('input[type="password"]').fill('Telesoin2026!');
    await page.getByRole('button', { name: 'Se connecter' }).click();

    // Un usager n'a qu'un espace : lui présenter un menu d'un seul élément est une étape de plus,
    // pas une clarté de plus. Il s'y rend sous un nom lisible — le domaine, lui, le reconnaît à
    // l'identifiant de sa fiche.
    await expect(page).toHaveURL(new RegExp(`/mon-espace/${USAGER}`));
  });

  test('un refus se dit sans révéler laquelle des deux causes', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page, { sessionRefusee: true });
    await page.goto('/connexion');

    await page.getByLabel('Identifiant').fill('inf.tremblay');
    await page.locator('input[type="password"]').fill('MauvaisMotDePasse');
    await page.getByRole('button', { name: 'Se connecter' }).click();

    // Distinguer « ce compte n'existe pas » de « ce mot de passe est faux » offrirait la liste des
    // comptes existants à qui essaie.
    await expect(page.getByRole('alert')).toContainText(/Identifiant ou mot de passe incorrect/);
    await expect(page).toHaveURL(/\/connexion/);
  });

  test('les comptes de démonstration remplissent le formulaire sans le soumettre', async ({
    page,
  }) => {
    await seDeconnecter(page);
    await simulerLApi(page);
    await page.goto('/connexion');

    // Le repli s'ouvre par son résumé : « details » n'expose pas de rôle « group » stable.
    await page.getByText('Comptes de démonstration').click();
    await page.getByRole('button', { name: /Louise Tremblay/ }).click();

    // Rempli, non soumis : la connexion reste un geste explicite.
    await expect(page.getByLabel('Identifiant')).toHaveValue('louise.tremblay');
    await expect(page).toHaveURL(/\/connexion/);
  });

  test('la session survit à un rechargement de page', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page, { session: SESSION_INTERVENANTE });
    await page.goto('/connexion');
    await page.getByLabel('Identifiant').fill('inf.tremblay');
    await page.locator('input[type="password"]').fill('Telesoin2026!');
    await page.getByRole('button', { name: 'Se connecter' }).click();
    await expect(page).toHaveURL(/\/(accueil|tableau-bord)/);

    await page.reload();

    // Une session qui se perd au rechargement renvoie à la connexion au premier retour arrière.
    await expect(page).not.toHaveURL(/\/connexion/);
  });

  test('offre des cibles confortables sur le bouton de connexion', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page);
    await page.goto('/connexion');

    const boite = await page.getByRole('button', { name: 'Se connecter' }).boundingBox();
    expect(boite?.height ?? 0).toBeGreaterThanOrEqual(44);
  });

  test("respecte l'accessibilité WCAG 2.1 AA", async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page);
    await page.goto('/connexion');
    await expect(page.getByRole('heading', { name: 'VINA TÉLÉSOIN' })).toBeVisible();

    await verifierLAccessibilite(page, 'Connexion');
  });
});

test.describe('Mon compte — professionnel', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page, { monCompte: DONNEES.monCompteIntervenant });
    await page.goto('/mon-compte');
  });

  test('se joint depuis l’en-tête, sans connaître l’adresse', async ({ page }) => {
    await page.goto('/tableau-bord');
    // Depuis la refonte (US-568), le nom ouvre le panneau du compte, qui mène à « Mon compte ».
    await page.getByRole('button', { name: /Infirmière Tremblay/ }).click();
    await page.getByRole('region', { name: 'Votre compte' }).getByRole('link', { name: 'Mon compte' }).click();

    await expect(page.getByRole('heading', { name: 'Mon compte' })).toBeVisible();
  });

  test('décrit chaque habilitation par ce qu’elle permet', async ({ page }) => {
    await expect(page.getByText('Intervenant clinique')).toBeVisible();
    await expect(page.getByText(/traitez les alertes/)).toBeVisible();

    // Un code d'habilitation ne dit rien à la personne qui le porte : une habilitation excessive
    // ne se repère que si sa portée est écrite en clair.
    await expect(page.getByText('ROLE_TS_INTERVENANT')).toHaveCount(0);
  });

  test('montre les équipes et leur point de service', async ({ page }) => {
    await expect(page.getByText('Soutien à domicile — secteur Nord')).toBeVisible();
    await expect(page.getByText('CLSC-NORD')).toBeVisible();
  });

  test('FONC-T03 — propose les métiers du référentiel de l’établissement, le sien présélectionné', async ({ page }) => {
    const metier = page.getByLabel('Métier', { exact: true });

    // Le métier choisi est une valeur du référentiel, transmise par son identifiant : renommée ou
    // complétée par l'administration, elle paraît ici sans livraison.
    await expect(metier).toHaveValue('0000002a-0000-4000-8000-000000000001');
    await expect(metier.getByRole('option', { name: 'Inhalothérapeute' })).toHaveCount(1);
    await expect(metier.getByRole('option')).toHaveCount(12);
  });

  test('ne montre pas à un professionnel la section réservée à l’usager', async ({ page }) => {
    await expect(page.getByRole('heading', { name: 'Qui a accès à mon suivi' })).toHaveCount(0);
  });

  test('permet de fermer la session', async ({ page }) => {
    await page.getByRole('button', { name: 'Se déconnecter' }).click();

    await expect(page).toHaveURL(/\/connexion/);
  });

  test("respecte l'accessibilité WCAG 2.1 AA", async ({ page }) => {
    await expect(page.getByRole('heading', { name: 'Mon compte' })).toBeVisible();

    await verifierLAccessibilite(page, 'Mon compte — professionnel');
  });
});

test.describe('Mon compte — usager et retrait de consentement', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page, { monCompte: DONNEES.monCompteUsager });
    await page.goto('/mon-compte');
  });

  test('montre qui a accès au suivi, et à quel titre', async ({ page }) => {
    await expect(page.getByRole('heading', { name: 'Qui a accès à mon suivi' })).toBeVisible();
    await expect(page.getByText('proche.demonstration', { exact: true })).toBeVisible();
    await expect(page.getByText(/Peut voir votre suivi, transmettre une mesure/)).toBeVisible();
  });

  test('conserve la trace d’un accès déjà retiré', async ({ page }) => {
    // Masquer un accès révoqué donnerait à croire qu'il n'a jamais existé, alors que c'est
    // précisément ce que l'usager vient vérifier quand il doute.
    await expect(page.getByText(/Retiré le/)).toBeVisible();
  });

  test('annonce que le retrait n’a pas à être justifié', async ({ page }) => {
    await expect(page.getByText(/sans avoir à vous justifier/)).toBeVisible();
  });

  test('retire un accès, en montrant d’abord ce que cela fait', async ({ page }) => {
    const requetes: string[] = [];
    page.on('request', (requete) => {
      if (requete.url().includes('/revocation')) {
        requetes.push(`${requete.method()} ${new URL(requete.url()).pathname}`);
      }
    });

    await page.getByRole('button', { name: /Retirer l'accès de proche.demonstration/ }).click();

    // La conséquence reste lisible pendant qu'on écrit le motif — une boîte de dialogue du
    // navigateur ne montre que sa propre phrase.
    await expect(page.getByText(/ne verra plus votre suivi, dès la confirmation/)).toBeVisible();

    await page.getByLabel(/Motif/).fill('Je préfère garder cela pour moi');
    await page.getByRole('button', { name: 'Confirmer le retrait' }).click();

    await expect(page.getByText(/ne voit plus votre suivi/)).toBeVisible();
    expect(requetes).toEqual([
      // POST et non DELETE : le motif voyage dans le corps, et un corps sur DELETE se perd chez
      // certains mandataires.
      'POST /api/suivis/consentements/cc000000-0000-4000-8000-000000000001/revocation',
    ]);
  });

  test('n’envoie rien si le retrait est annulé', async ({ page }) => {
    let appelee = false;
    page.on('request', (requete) => {
      appelee = appelee || requete.url().includes('/revocation');
    });

    await page.getByRole('button', { name: /Retirer l'accès de proche.demonstration/ }).click();
    await page.getByRole('button', { name: 'Annuler' }).click();

    await expect(page.getByText(/ne verra plus votre suivi/)).toHaveCount(0);
    expect(appelee).toBe(false);
  });

  test("respecte l'accessibilité WCAG 2.1 AA, formulaire de retrait ouvert", async ({ page }) => {
    await page.getByRole('button', { name: /Retirer l'accès de proche.demonstration/ }).click();
    await expect(page.getByLabel(/Motif/)).toBeVisible();

    await verifierLAccessibilite(page, 'Mon compte — retrait de consentement');
  });
});

const USAGER_DU_DOSSIER = '44444444-4444-4444-8444-444444444444';

test.describe('Messagerie et appel, côté navigateur', () => {
  test('écrit par HTTP, et non par la voie temps réel', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    const courtier = await simulerLeTempsReel(page);
    await page.goto(`/usagers/${USAGER_DU_DOSSIER}/notes-et-formulaires`);

    await courtier.attendreLAbonnement(`/topic/usagers/${USAGER_DU_DOSSIER}/messages`);

    const ecritures: string[] = [];
    page.on('request', (requete) => {
      if (requete.method() === 'POST' && requete.url().includes('/messages')) {
        ecritures.push(requete.postData() ?? '');
      }
    });

    await page.getByLabel('Nouveau message').fill('Bonjour, comment allez-vous aujourd’hui ?');
    await page.getByRole('button', { name: 'Envoyer le message' }).click();

    // La diffusion est un effet de bord de l'écriture, jamais sa condition : si l'on écrivait par
    // la voie temps réel, un message pourrait paraître à l'écran sans être au dossier.
    await expect.poll(() => ecritures.length).toBeGreaterThan(0);
    expect(JSON.parse(ecritures[0])).toMatchObject({
      contenu: 'Bonjour, comment allez-vous aujourd’hui ?',
    });
    expect(courtier.envoisDuClient().filter((trame) => trame.commande === 'SEND')).toEqual([]);
  });

  test('ne déclare aucune identité dans la trame de connexion : la session fait foi', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    const courtier = await simulerLeTempsReel(page);
    await page.goto(`/usagers/${USAGER_DU_DOSSIER}/notes-et-formulaires`);

    await courtier.attendreLAbonnement(`/topic/usagers/${USAGER_DU_DOSSIER}/messages`);

    const connexion = courtier.envoisDuClient().find((trame) => trame.commande === 'CONNECT');

    // ADR-0022 : une identité déclarée par le client permettait de se faire passer pour n'importe
    // qui. Le témoin de session, joint par le navigateur à la poignée de main, en tient lieu.
    expect(connexion).toBeDefined();
    expect(Object.keys(connexion?.entetes ?? {}).filter((nom) => nom.startsWith('X-Telesoin'))).toEqual([]);
  });

  test('affiche un message reçu sans que la page soit rechargée', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page, { monCompte: DONNEES.monCompteUsager });

    // Le fil est relu depuis le serveur à chaque réception, plutôt que complété avec la charge
    // reçue : la vue reste ainsi exactement celle que rendrait un rechargement de page, et un
    // message ne peut pas s'afficher différemment selon la voie par laquelle il est arrivé.
    const nouveau = {
      identifiant: 'ms000000-0000-4000-8000-000000000009',
      auteur: 'inf.tremblay',
      roleAuteur: 'INTERVENANT',
      libelleRoleAuteur: 'Intervenant clinique',
      contenu: 'Vos mesures sont bien reçues, tout est normal.',
      envoyeA: '2026-08-18T13:00:00Z',
      lu: false,
    };
    let filEnrichi = false;
    await page.route('**/api/communication/usagers/*/messages**', async (route) => {
      if (route.request().method() !== 'GET') {
        await route.fallback();
        return;
      }
      const elements = filEnrichi ? [nouveau, ...DONNEES.messages.elements] : DONNEES.messages.elements;
      await route.fulfill({ json: { ...DONNEES.messages, elements, total: elements.length } });
    });

    const courtier = await simulerLeTempsReel(page);
    await page.goto(`/mon-espace/${USAGER}`);

    await courtier.attendreLAbonnement(`/topic/usagers/${USAGER}/messages`);

    filEnrichi = true;
    await courtier.publier(`/topic/usagers/${USAGER}/messages`, nouveau);

    await expect(page.getByText('Vos mesures sont bien reçues, tout est normal.')).toBeVisible();
  });

  test('signale la liaison dégradée plutôt que de rester silencieuse', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page, { monCompte: DONNEES.monCompteUsager });

    // Aucune route WebSocket : la poignée de main échoue, comme derrière un pare-feu d'entreprise.
    await page.routeWebSocket('**/ws/telesoin', (route) => route.close());
    await page.goto(`/mon-espace/${USAGER}`);

    // Un usager qui ignore que sa voie est coupée croit que personne ne lui écrit.
    await expect(page.getByText(/La liaison instantanée n'a pas pu s'établir/)).toBeVisible({
      // Trois tentatives séparées par un délai qui double (deux, puis quatre secondes) : la bascule
      // prend quelques secondes, et c'est voulu — basculer au premier hoquet afficherait une panne
      // là où il n'y a qu'un changement de réseau.
      timeout: 45_000,
    });
  });

  test('un droit retiré arrête la voie, le dit une fois, et ne se reconnecte pas en boucle', async ({
    page,
  }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page, { monCompte: DONNEES.monCompteUsager });
    const courtier = await simulerLeTempsReel(page);
    await page.goto(`/mon-espace/${USAGER}`);
    await courtier.attendreLAbonnement(`/topic/usagers/${USAGER}/messages`);

    // Ce que fait le serveur quand le consentement est retiré : ERROR, puis fermeture (ADR-0022).
    courtier.retirerLeDroit('Lecture du dossier refusée.');

    const avis = page.getByRole('region', { name: 'Messages' });
    await expect(avis.getByText('Mises à jour en direct interrompues')).toBeVisible();
    await expect(
      page.getByText(/Les mises à jour en direct de ce dossier sont interrompues/),
    ).toBeVisible();
    // L'explication par le réseau serait fausse : rien n'y est en panne.
    await expect(page.getByText(/La liaison instantanée n'a pas pu s'établir/)).toHaveCount(0);
    // L'avis ne vole pas le focus : la personne reste où elle était.
    await expect(avis.locator(':focus')).toHaveCount(0);

    // Au-delà des délais de reprise d'une panne : une boucle aurait déjà rouvert la connexion.
    await page.waitForTimeout(8_000);
    // La voie du dossier ne s'y réabonne pas; la file de la personne, elle, n'a pas été refusée et reste ouverte.
    const abonnementsAuDossier = courtier.envoisDuClient().filter((trame) => trame.commande === 'SUBSCRIBE'
      && trame.entetes['destination'] === `/topic/usagers/${USAGER}/messages`);
    expect(abonnementsAuDossier.length).toBe(1);
    const connexions = courtier.envoisDuClient().filter((trame) => trame.commande === 'CONNECT');
    expect(connexions.length, 'aucune connexion rouverte après le refus').toBe(2);
    // Dit une fois : l'avis se ferme seul après 3 s (WCAG 2.2.1), et aucune reprise ne le fait reparaître.
    await expect(avis.getByText('Mises à jour en direct interrompues')).toHaveCount(0);

    await verifierAucunRecouvrementGeneral(page, 'Mon espace — temps réel retiré');
    await verifierLAccessibilite(page, 'Mon espace — temps réel retiré');
  });
});

test.describe('Appel entrant', () => {
  const APPEL = {
    identifiant: 'ap000000-0000-4000-8000-000000000042',
    usager: USAGER,
    nature: '0000000e-0000-4000-8000-000000000001',
    libelleNature: 'Suivi programmé',
    avecVideo: true,
    etat: 'OUVERT',
    libelleEtat: 'Ouvert',
    ouvertPar: 'inf.tremblay',
    ouvertA: '2026-08-18T13:00:00Z',
    termineA: null,
    participants: ['inf.tremblay'],
    dureeSecondes: null,
    alerteLiee: null,
    enregistre: false,
  };

  test('fait sonner l’écran de l’usager appelé', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page, { monCompte: DONNEES.monCompteUsager });
    const courtier = await simulerLeTempsReel(page);
    await page.goto(`/mon-espace/${USAGER}`);

    await courtier.attendreLAbonnement(`/topic/usagers/${USAGER}/appels`);
    await courtier.publier(`/topic/usagers/${USAGER}/appels`, APPEL);

    const sonnerie = page.getByRole('alertdialog', { name: /Appel vidéo/ });
    await expect(sonnerie).toBeVisible();
    await expect(sonnerie.getByRole('button', { name: 'Répondre' })).toBeVisible();
  });

  test('ne décroche pas tout seul', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page, { monCompte: DONNEES.monCompteUsager });
    const courtier = await simulerLeTempsReel(page);
    await page.goto(`/mon-espace/${USAGER}`);

    await courtier.attendreLAbonnement(`/topic/usagers/${USAGER}/appels`);
    await courtier.publier(`/topic/usagers/${USAGER}/appels`, APPEL);
    await expect(page.getByRole('alertdialog')).toBeVisible();

    // Une caméra qui s'allume sans geste de l'usager est une caméra dans son salon.
    await expect(page.getByRole('region', { name: 'Appel en cours' })).toHaveCount(0);
  });

  test('rappelle que l’appel ne sera pas enregistré, avant de décrocher', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page, { monCompte: DONNEES.monCompteUsager });
    const courtier = await simulerLeTempsReel(page);
    await page.goto(`/mon-espace/${USAGER}`);

    await courtier.attendreLAbonnement(`/topic/usagers/${USAGER}/appels`);
    await courtier.publier(`/topic/usagers/${USAGER}/appels`, APPEL);

    // Une garantie qu'on ne peut pas lire n'en est pas une pour la personne qui décroche.
    await expect(page.getByText(/cet appel ne sera pas enregistré/)).toBeVisible();
  });

  test('disparaît quand l’appelant raccroche', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page, { monCompte: DONNEES.monCompteUsager });
    const courtier = await simulerLeTempsReel(page);
    await page.goto(`/mon-espace/${USAGER}`);

    await courtier.attendreLAbonnement(`/topic/usagers/${USAGER}/appels`);
    await courtier.publier(`/topic/usagers/${USAGER}/appels`, APPEL);
    await expect(page.getByRole('alertdialog')).toBeVisible();

    // Une invitation qui subsiste après que l'appelant a raccroché conduit à rejoindre une salle
    // vide, et à croire que la liaison est cassée.
    await courtier.publier(`/topic/usagers/${USAGER}/appels`, {
      ...APPEL,
      etat: 'MANQUE',
      libelleEtat: 'Manqué',
      termineA: '2026-08-18T13:02:00Z',
    });

    await expect(page.getByRole('alertdialog')).toHaveCount(0);
  });

  test('ne sonne pas chez celui qui appelle', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    const courtier = await simulerLeTempsReel(page);
    await page.goto(`/usagers/${USAGER_DU_DOSSIER}/notes-et-formulaires`);

    await courtier.attendreLAbonnement(`/topic/usagers/${USAGER_DU_DOSSIER}/appels`);
    await courtier.publier(`/topic/usagers/${USAGER_DU_DOSSIER}/appels`, {
      ...APPEL,
      usager: USAGER_DU_DOSSIER,
    });

    // « inf.tremblay » figure parmi les participants : elle est déjà dans la salle.
    await expect(page.getByRole('alertdialog')).toHaveCount(0);
  });

  test('ne resonne pas pour un appel qu’on a écarté', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page, { monCompte: DONNEES.monCompteUsager });
    const courtier = await simulerLeTempsReel(page);
    await page.goto(`/mon-espace/${USAGER}`);

    await courtier.attendreLAbonnement(`/topic/usagers/${USAGER}/appels`);
    await courtier.publier(`/topic/usagers/${USAGER}/appels`, APPEL);
    await page.getByRole('button', { name: 'Pas maintenant' }).click();
    await expect(page.getByRole('alertdialog')).toHaveCount(0);

    // Le serveur republie l'état de l'appel à chaque changement : une bannière qui reviendrait à
    // chaque republication rendrait l'écran inutilisable.
    await courtier.publier(`/topic/usagers/${USAGER}/appels`, APPEL);
    await page.waitForTimeout(300);

    await expect(page.getByRole('alertdialog')).toHaveCount(0);
  });

  test('offre des cibles confortables sur « Répondre »', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page, { monCompte: DONNEES.monCompteUsager });
    const courtier = await simulerLeTempsReel(page);
    await page.goto(`/mon-espace/${USAGER}`);

    await courtier.attendreLAbonnement(`/topic/usagers/${USAGER}/appels`);
    await courtier.publier(`/topic/usagers/${USAGER}/appels`, APPEL);

    const boite = await page
      .getByRole('button', { name: 'Répondre', exact: true })
      .boundingBox();
    expect(boite?.height ?? 0).toBeGreaterThanOrEqual(44);
  });

  test("respecte l'accessibilité WCAG 2.1 AA, sonnerie affichée", async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page, { monCompte: DONNEES.monCompteUsager });
    const courtier = await simulerLeTempsReel(page);
    await page.goto(`/mon-espace/${USAGER}`);

    await courtier.attendreLAbonnement(`/topic/usagers/${USAGER}/appels`);
    await courtier.publier(`/topic/usagers/${USAGER}/appels`, APPEL);
    await expect(page.getByRole('alertdialog')).toBeVisible();

    await verifierLAccessibilite(page, 'Espace usager — appel entrant');
  });
});
