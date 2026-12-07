import { expect, test } from '@playwright/test';

import { verifierAucunElementColle, verifierEspacementDesPetitesCibles } from '../librairie/espacements-et-focus';
import { LARGEURS, verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * Espacements (ADR-0146) : aucun touchable collé à un autre à moins de 8 px, aucun bouton collé à un libellé, à un
 * titre ou au bord de sa boîte, et le cercle de 44 px des petites cibles libre — l'application s'adresse d'abord à
 * des personnes âgées.
 */
async function verifierLesEspacements(page: import('@playwright/test').Page, intitule: string) {
  await verifierAucunElementColle(page, intitule);
  await verifierEspacementDesPetitesCibles(page, intitule, 44);
}

/**
 * Mise en page de l'application mobile, éprouvée par son rendu web.
 *
 * <p>L'application est écrite en React Native ; jusqu'ici, rien n'en vérifiait la géométrie —
 * seul le compilateur passait dessus. Or c'est là que se logent les défauts qu'aucune relecture ne
 * voit : une pastille de compteur qui recouvre son pictogramme dès qu'un onglet de plus se partage
 * la largeur, un libellé qui pousse la barre hors de l'écran.
 *
 * <p>Le rendu web d'Expo n'est pas le rendu natif, et ces essais ne prétendent pas le remplacer :
 * une ombre ou une police peuvent différer. Mais la <strong>boîte</strong> de chaque élément est
 * calculée par le même moteur de disposition (Yoga), et c'est la boîte qui décide des
 * chevauchements et des débordements. Ce qui se croise ici se croise sur l'appareil.
 */

const LARGEURS_TELEPHONE = LARGEURS.filter((format) => format.largeur <= 768);

test.describe('Application mobile — mise en page', () => {
  for (const format of LARGEURS_TELEPHONE) {
    test(`l’écran de connexion tient dans « ${format.nom} »`, async ({ page }) => {
      await page.setViewportSize({ width: format.largeur, height: format.hauteur });
      await page.goto('/');
      await expect(page.getByText(/VINA/i).first()).toBeVisible({ timeout: 20_000 });

      const intitule = `Mobile — connexion — ${format.nom}`;
      await verifierAucunDebordement(page, intitule);
      await verifierAucunRecouvrementGeneral(page, intitule);
      await verifierLesEspacements(page, intitule);
    });
  }

  test('les cibles de la connexion restent confortables', async ({ page }) => {
    await page.setViewportSize({ width: 320, height: 720 });
    await page.goto('/');
    await expect(page.getByText(/VINA/i).first()).toBeVisible({ timeout: 20_000 });

    // 44 px : l'application s'adresse d'abord à des personnes âgées.
    const petites = await page.evaluate(() => {
      const trop: string[] = [];
      document.querySelectorAll('[role="button"], [role="tab"], button, input').forEach((element) => {
        const boite = element.getBoundingClientRect();
        if (boite.height > 0 && boite.height < 44) {
          trop.push(`${(element.textContent ?? '').trim().slice(0, 24) || element.tagName} → ${Math.round(boite.height)} px`);
        }
      });
      return trop;
    });

    expect(petites, 'cibles de moins de 44 px').toEqual([]);
  });
});

/**
 * La barre d'onglets, une fois la session ouverte.
 *
 * <p>C'est là qu'un défaut se cachait : la pastille de compteur était posée à droite de l'onglet,
 * à distance fixe. Sur cinq onglets, elle tombait à côté du pictogramme ; le sixième onglet a
 * resserré la largeur, et elle s'est mise à le recouvrir. Rien ne l'aurait dit — l'application
 * n'était vérifiée que par le compilateur.
 *
 * <p>Le serveur est simulé : ces essais portent sur la géométrie, non sur les données, et les
 * faire dépendre de la pile en conteneurs les rendrait fragiles pour rien.
 */
test.describe('Application mobile — barre d’onglets', () => {
  /*
   * Deux messages non lus : c'est la pastille qu'on vient vérifier, et elle n'apparaît qu'à partir
   * d'un message. Un jeu vide ne prouverait rien du défaut cherché.
   */
  const MESSAGES = [
    { identifiant: '1', contenu: 'Bonjour madame Tremblay.', auteur: 'inf.tremblay', roleAuteur: 'INTERVENANT', envoyeA: '2026-08-20T10:00:00Z', lu: false },
    { identifiant: '2', contenu: 'Avez-vous pu vous peser ?', auteur: 'inf.tremblay', roleAuteur: 'INTERVENANT', envoyeA: '2026-08-20T11:00:00Z', lu: false },
  ];

  /** Conforme au contrat « Espace » : les champs y sont lus sans garde, un manquant blanchit l'écran. */
  const ESPACE = {
    usager: 'Tremblay, Louise',
    codeProtocole: 'MPOC',
    taches: [],
    dernieresMesures: [],
    toutEstFait: true,
  };

  /** Onglets que le serveur ouvre (US-105) : tous, sauf quand un essai en ferme. */
  let ongletsOuverts = ['accueil', 'taches', 'questionnaires', 'messages', 'sante', 'fiches', 'compte'];
  test.afterEach(() => {
    ongletsOuverts = ['accueil', 'taches', 'questionnaires', 'messages', 'sante', 'fiches', 'compte'];
  });

  function reponsePour(url: string): unknown {
    if (url.includes('/api/navigation')) return ongletsOuverts.map((chemin) => ({ chemin, module: 'simule' }));
    // Le fil est paginé : « elements », non une liste nue. Rendre une liste laissait la pastille
    // à zéro — et l'essai qui la vérifie ne vérifiait alors plus rien.
    if (url.includes('/messages')) return { elements: MESSAGES, page: 0, taille: 50, total: MESSAGES.length };
    if (url.includes('/remises')) return [];
    if (url.includes('/prochaines-visites')) return [];
    if (url.includes('/ouverts')) return [];
    if (url.includes('mes-acces')) return [];
    if (url.includes('/mon-compte') || url.includes('/profils/moi')) return {};
    if (url.includes('/professions')) return [];
    if (url.includes('/correspondants')) return [];
    if (url.includes('/rappels')) return [];
    /*
     * La session ouverte, avec l'identité métier en guise d'identifiant.
     *
     * L'application ne choisit plus un profil de démonstration : elle ouvre une session par mot de
     * passe, et c'est le serveur qui dit qui est là. Le rôle rendu ici décide de ce que l'écran
     * suivant montre — « usager » ouvre directement son dossier, un accompagnant devrait d'abord
     * choisir qui il accompagne.
     */
    if (url.includes('/api/session')) {
      return {
        identifiant: '11111111-1111-4111-8111-111111111111',
        nomAffichage: 'Madame Tremblay',
        etablissement: 'SQ-CN',
        nomEtablissement: 'Capitale-Nationale',
        roles: ['ROLE_TS_USAGER'],
        motDePasseAChanger: false,
        jetonAntiRejeu: 'jeton-d-essai',
      };
    }
    // Tout le reste relève de l'espace de l'usager, qui rend un objet, non une liste.
    return ESPACE;
  }

  async function ouvrirLaSession(page: import('@playwright/test').Page) {
    await page.route('**/api/**', async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(reponsePour(route.request().url())),
      });
    });

    await page.goto('/');
    // Vraie connexion : identifiant et mot de passe, comme dans l'application livrée. Le choix de
    // profil de démonstration n'existe plus — il ne vérifiait rien et empêchait de joindre un
    // serveur réel.
    await page.getByLabel('Votre identifiant').fill('louise.tremblay');
    await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
    await page.getByRole('button', { name: 'Me connecter' }).click();
    await expect(page.getByRole('tablist')).toBeVisible({ timeout: 20_000 });
  }

  test('un module non offert retire son onglet; « Compte » demeure toujours (US-105)', async ({ page }) => {
    // Le contenu éducatif et les questionnaires sont désactivés pour l'établissement; même un
    // serveur qui omettrait « compte » ne doit pas priver la personne de la déconnexion.
    ongletsOuverts = ['taches', 'messages', 'sante'];
    await ouvrirLaSession(page);

    const onglets = page.getByRole('tab');
    await expect(onglets).toHaveCount(4);
    await expect(page.getByRole('tab', { name: /Mes fiches et questionnaires/ })).toHaveCount(0);
    await expect(page.getByRole('tab', { name: /Accueil/ })).toHaveCount(0);
    await expect(page.getByRole('tab', { name: /Mon compte/ })).toBeVisible();
    await verifierAucunDebordement(page, 'Mobile — onglets réduits par les modules');
  });

  for (const format of LARGEURS_TELEPHONE) {
    test(`la barre d’onglets tient dans « ${format.nom} »`, async ({ page }) => {
      await page.setViewportSize({ width: format.largeur, height: format.hauteur });
      await ouvrirLaSession(page);

      const intitule = `Mobile — onglets — ${format.nom}`;
      await verifierAucunDebordement(page, intitule);
      await verifierLesEspacements(page, intitule);

      /*
       * La pastille se tient au coin supérieur droit du pictogramme.
       *
       * On ne lui interdit pas de le recouvrir : une pastille de compteur mord toujours un peu sur
       * son icône, c'est la convention et elle se lit bien. Ce qui était fautif est autre chose —
       * posée à distance fixe du bord droit de l'onglet, elle dérivait à mesure que les onglets
       * rétrécissaient, jusqu'à se retrouver *à gauche* du pictogramme et à en masquer le début.
       * La règle vérifiable est donc sa position relative, non l'absence de recouvrement.
       */
      const malPlacees = await page.evaluate(() => {
        const fautes: string[] = [];
        const feuilles = (racine: Element) =>
          Array.from(racine.querySelectorAll('div')).filter((element) => element.children.length === 0);

        document.querySelectorAll('[role="tab"]').forEach((onglet) => {
          const contenus = feuilles(onglet);
          const pictogramme = contenus.find((element) => /\p{Emoji}/u.test(element.textContent ?? ''));
          const chiffre = contenus.find((element) => /^\d+\+?$/.test((element.textContent ?? '').trim()));
          if (!pictogramme || !chiffre) {
            return;
          }

          // La pastille elle-même, non le chiffre qu'elle contient : c'est elle qui porte la
          // couleur, donc elle qui masque. On remonte tant que l'on n'englobe pas le pictogramme.
          let pastille: Element = chiffre;
          while (pastille.parentElement && !pastille.parentElement.contains(pictogramme)) {
            pastille = pastille.parentElement;
          }

          const icone = pictogramme.getBoundingClientRect();
          const boite = pastille.getBoundingClientRect();
          const nom = (onglet.textContent ?? '').trim().slice(0, 16);

          if ((boite.left + boite.right) / 2 <= (icone.left + icone.right) / 2) {
            fautes.push(`${nom} : la pastille est à gauche du pictogramme, elle en masque le début`);
          }
          if (boite.bottom > (icone.top + icone.bottom) / 2) {
            fautes.push(`${nom} : la pastille descend sous le milieu du pictogramme`);
          }
          if (boite.left < onglet.getBoundingClientRect().left - 1) {
            fautes.push(`${nom} : la pastille déborde sur l'onglet voisin`);
          }
        });
        return fautes;
      });
      expect(malPlacees, `Position de la pastille — ${intitule}`).toEqual([]);
    });
  }

  test('aucun libellé d’onglet n’est tronqué, même sur le plus petit téléphone', async ({ page }) => {
    await page.setViewportSize({ width: 320, height: 720 });
    await ouvrirLaSession(page);

    /*
     * Un libellé coupé ne se lit pas.
     *
     * « Questi… », « Messa… », « Mon c… » : à trois cent vingt points, les six libellés étaient
     * tous tronqués. L'application s'adresse d'abord à des personnes âgées, qui ne devineront pas
     * la fin du mot — et le pictogramme seul ne distingue pas « Mes fiches » de « Mes mesures ».
     */
    const tronques = await page.evaluate(() => {
      const coupes: string[] = [];
      document.querySelectorAll('[role="tab"]').forEach((onglet) => {
        onglet.querySelectorAll('div').forEach((element) => {
          if (element.children.length > 0) {
            return;
          }
          const texte = (element.textContent ?? '').trim();
          // Le pictogramme et le compteur ne sont pas des libellés.
          if (!texte || /^\d+\+?$/.test(texte) || /\p{Emoji}/u.test(texte)) {
            return;
          }
          if (element.scrollWidth > element.clientWidth + 1) {
            coupes.push(`« ${texte} » (${element.scrollWidth} px pour ${element.clientWidth} px)`);
          }
        });
      });
      return coupes;
    });

    expect(tronques, 'libellés tronqués dans la barre d’onglets').toEqual([]);
  });

  test('chaque onglet reste une cible confortable', async ({ page }) => {
    await page.setViewportSize({ width: 320, height: 720 });
    await ouvrirLaSession(page);

    const petits = await page.evaluate(() =>
      Array.from(document.querySelectorAll('[role="tab"]'))
        .map((onglet) => ({ nom: (onglet.textContent ?? '').trim().slice(0, 18), boite: onglet.getBoundingClientRect() }))
        .filter(({ boite }) => boite.height < 44 || boite.width < 44)
        .map(({ nom, boite }) => `${nom} → ${Math.round(boite.width)} × ${Math.round(boite.height)} px`),
    );

    expect(petits, 'onglets trop petits pour un doigt').toEqual([]);
  });
});

/**
 * Le second facteur, sur le téléphone.
 *
 * <p>Il manquait, et c'était un blocage complet : une personne qui inscrit un second facteur depuis
 * l'interface web ne pouvait plus ouvrir sa session sur son téléphone du tout. Le mot de passe
 * était accepté, la réponse ne contenait rien, et l'application entrait dans une coquille où chaque
 * écran était refusé.
 *
 * <p>Ce que ces essais vérifient : que la seconde étape <strong>remplace</strong> la première — un
 * champ de mot de passe qui subsisterait ferait conclure à un échec —, que la voie du code de
 * secours est offerte là où l'on en a besoin, et que le tout tient sur le plus petit téléphone.
 */
test.describe('Application mobile — second facteur', () => {
  const SESSION_COMPLETE = {
    identifiant: '11111111-1111-4111-8111-111111111111',
    nomAffichage: 'Madame Tremblay',
    etablissement: 'SQ-CN',
    nomEtablissement: 'Capitale-Nationale',
    roles: ['ROLE_TS_USAGER'],
    motDePasseAChanger: false,
    jetonAntiRejeu: 'jeton-d-essai',
  };

  async function arriverALEtapeDuCode(page: import('@playwright/test').Page) {
    await page.route('**/api/**', async (route) => {
      const url = route.request().url();
      const corps = url.includes('/api/session/second-facteur')
        ? SESSION_COMPLETE
        : url.endsWith('/api/session')
          ? // La première étape ne rend rien de l'identité : ni nom, ni rôles, ni établissement.
            // Les rendre « en attendant » suffirait à contourner le facteur.
            { roles: [], motDePasseAChanger: false, jetonAntiRejeu: 'jeton-d-essai', secondFacteurExige: true }
          : { usager: 'Tremblay, Louise', codeProtocole: 'MPOC', taches: [], dernieresMesures: [], toutEstFait: true };
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(corps) });
    });

    await page.goto('/');
    await page.getByLabel('Votre identifiant').fill('louise.tremblay');
    await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
    await page.getByRole('button', { name: 'Me connecter' }).click();
    await expect(page.getByLabel('Code à six chiffres')).toBeVisible({ timeout: 20_000 });
  }

  test('la saisie du code remplace le mot de passe, elle ne s’y ajoute pas', async ({ page }) => {
    await page.setViewportSize({ width: 320, height: 720 });
    await arriverALEtapeDuCode(page);

    await expect(page.getByLabel('Votre mot de passe')).toHaveCount(0);
    // La sortie de secours est offerte ici, non cachée dans une aide : c'est au moment où le
    // téléphone d'authentification manque qu'on en a besoin.
    await expect(
      page.getByRole('button', { name: /code de secours/i }),
    ).toBeVisible();
  });

  test('le code de secours accepte les lettres, ce qu’un pavé numérique interdirait', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 320, height: 720 });
    await arriverALEtapeDuCode(page);

    await page.getByRole('button', { name: /Je n’ai pas mon application|Je n'ai pas mon application/ }).click();
    const champ = page.getByLabel('Code de secours');
    await expect(champ).toBeVisible();
    await champ.fill('ABCDE-FGHJK');
    await expect(champ).toHaveValue('ABCDE-FGHJK');
  });

  test('un code accepté ouvre la session pour de bon', async ({ page }) => {
    await page.setViewportSize({ width: 320, height: 720 });
    await arriverALEtapeDuCode(page);

    await page.getByLabel('Code à six chiffres').fill('123456');
    await page.getByRole('button', { name: 'Continuer' }).click();

    // La barre d'onglets n'apparaît qu'une fois la session ouverte : c'est le seul témoin fiable
    // que la seconde étape a abouti.
    await expect(page.getByRole('tablist')).toBeVisible({ timeout: 20_000 });
  });

  for (const format of LARGEURS_TELEPHONE) {
    test(`l’étape du code tient dans « ${format.nom} »`, async ({ page }) => {
      await page.setViewportSize({ width: format.largeur, height: format.hauteur });
      await arriverALEtapeDuCode(page);

      const intitule = `Mobile — second facteur — ${format.nom}`;
      await verifierAucunDebordement(page, intitule);
      await verifierAucunRecouvrementGeneral(page, intitule);
      await verifierLesEspacements(page, intitule);
    });
  }
});

/**
 * L'écran « Mon compte », où vivent les réglages qu'on ne fait qu'une fois.
 *
 * <p>Il est le plus long de l'application et le plus hétérogène — identité, rôles, accès accordés,
 * questions de récupération, déconnexion. C'est là qu'un bloc ajouté pousse un autre hors de sa
 * place sans que personne ne s'en aperçoive : le défaut n'apparaît qu'à une largeur, et il faut
 * descendre jusqu'en bas pour le voir.
 */
test.describe('Application mobile — mon compte', () => {
  const SESSION = {
    identifiant: '11111111-1111-4111-8111-111111111111',
    nomAffichage: 'Madame Tremblay',
    etablissement: 'SQ-CN',
    nomEtablissement: 'Capitale-Nationale',
    roles: ['ROLE_TS_USAGER'],
    motDePasseAChanger: false,
    jetonAntiRejeu: 'jeton-d-essai',
  };

  const COMPTE = {
    identifiant: 'louise.tremblay',
    nomAffichage: 'Madame Tremblay',
    etablissement: 'Capitale-Nationale',
    estUnUsager: true,
    estUnProfessionnel: false,
    roles: [{ code: 'ROLE_TS_USAGER', libelle: 'Usagère', portee: 'Votre propre dossier' }],
    equipes: [],
    accesAccordes: [],
  };

  const VERSION = { numero: '0.1.0-SNAPSHOT', commit: '5354a8b', construiteLe: '2026-11-17T19:48:43.108Z' };

  async function ouvrirMonCompte(page: import('@playwright/test').Page) {
    await page.route('**/api/**', async (route) => {
      const url = route.request().url();
      let corps: unknown;
      if (url.includes('/questions-de-recuperation')) {
        // Aucune question rédigée : c'est l'état de la très grande majorité des comptes, et celui
        // où le bloc est le plus haut — donc celui qui déborderait s'il devait déborder.
        corps = { definies: false, nombre: 0 };
      } else if (url.includes('/nouveautes')) {
        // FONC-S12 — la version en service, telle que la construction l'écrit.
        corps = { version: VERSION, notes: [] };
      } else if (url.includes('/mon-compte')) {
        corps = COMPTE;
      } else if (url.includes('/api/session')) {
        corps = SESSION;
      } else if (url.includes('/messages')) {
        corps = { elements: [], page: 0, taille: 50, total: 0 };
      } else if (
        url.includes('/remises') || url.includes('/ouverts') || url.includes('mes-acces')
        || url.includes('/professions') || url.includes('/correspondants') || url.includes('/rappels')
      ) {
        corps = [];
      } else if (url.includes('/profils/moi')) {
        corps = {};
      } else {
        corps = { usager: 'Tremblay, Louise', codeProtocole: 'MPOC', taches: [], dernieresMesures: [], toutEstFait: true };
      }
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(corps) });
    });

    await page.goto('/');
    await page.getByLabel('Votre identifiant').fill('louise.tremblay');
    await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
    await page.getByRole('button', { name: 'Me connecter' }).click();
    await expect(page.getByRole('tablist')).toBeVisible({ timeout: 20_000 });
    await page.getByRole('tab', { name: /compte/i }).click();
    await expect(page.getByRole('heading', { name: /Si j.oublie mon mot de passe/ })).toBeVisible({
      timeout: 20_000,
    });
  }

  test('la version de la plateforme en service se lit dans « Mon compte » (FONC-S12)', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await ouvrirMonCompte(page);

    await expect(page.getByRole('heading', { name: 'Version de la plateforme' })).toBeVisible();
    await expect(page.getByText(`Version ${VERSION.numero}`)).toBeVisible();
    await expect(page.getByText(`Commit ${VERSION.commit}`)).toBeVisible();
  });

  test('les questions de récupération disent d’abord ce qu’elles ne font pas', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await ouvrirMonCompte(page);

    /*
     * La phrase qui compte le plus de cet écran.
     *
     * Sans elle, on prend ces questions pour un second mot de passe — et l'on y met moins de soin,
     * puisqu'« on pourra toujours rentrer ». Elle est affichée avant la saisie, non après :
     * la dire après serait un regret.
     */
    await expect(page.getByText(/ne rouvre pas votre compte/i)).toBeVisible();
  });

  for (const format of LARGEURS_TELEPHONE) {
    test(`« Mon compte » tient dans « ${format.nom} »`, async ({ page }) => {
      await page.setViewportSize({ width: format.largeur, height: format.hauteur });
      await ouvrirMonCompte(page);

      const intitule = `Mobile — mon compte — ${format.nom}`;
      await verifierAucunDebordement(page, intitule);
      await verifierAucunRecouvrementGeneral(page, intitule);
      await verifierLesEspacements(page, intitule);
    });
  }

  test('la rédaction des questions reste utilisable sur le plus petit téléphone', async ({
    page,
  }) => {
    await page.setViewportSize({ width: 320, height: 720 });
    await ouvrirMonCompte(page);
    await page.getByRole('button', { name: /Rédiger mes questions/ }).click();

    // Le bouton reste inactif tant que la règle du domaine ne peut être satisfaite : laisser
    // enregistrer pour recevoir un refus ferait ressaisir des réponses tapées au doigt.
    const enregistrer = page.getByRole('button', { name: /Enregistrer mes questions/ });
    await expect(enregistrer).toBeVisible();
    await expect(enregistrer).toBeDisabled();

    const intitule = 'Mobile — rédaction des questions — petit téléphone';
    await verifierAucunDebordement(page, intitule);
    await verifierAucunRecouvrementGeneral(page, intitule);
    await verifierLesEspacements(page, intitule);
  });
});
