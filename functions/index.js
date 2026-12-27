const functions = require("firebase-functions");
const admin = require("firebase-admin");

admin.initializeApp();
const db = admin.database();

const ACTIVE = ["Waiting", "Pending", "Next", "Serving"];

function clean(value) {
  return value == null ? "" : String(value).trim();
}

function isActive(status) {
  return ACTIVE.indexOf(clean(status)) !== -1;
}

function queueIsOpen(queue) {
  const status = clean(queue.status).toLowerCase();
  if (status === "paused" || status === "closed" || status === "inactive") return false;
  if (status === "open" || status === "active") return true;
  return queue.isActive === true;
}

async function requireCustomer(uid) {
  const snap = await db.ref("Users/" + uid).once("value");
  if (!snap.exists() || clean(snap.child("role").val()) !== "Customer") {
    throw new functions.https.HttpsError("permission-denied", "Only customer accounts can join queues.");
  }
}

async function findActiveToken(uid) {
  const snap = await db.ref("UserTokens/" + uid).once("value");
  let found = null;
  snap.forEach(function(child) {
    const item = child.val() || {};
    if (isActive(item.status)) {
      if (!found || Number(item.createdAt || 0) > Number(found.createdAt || 0)) {
        found = Object.assign({ tokenId: child.key }, item);
      }
    }
  });
  return found;
}

async function notify(uid, title, message, tokenId, queueId, status) {
  const ref = db.ref("Notifications/" + uid).push();
  await ref.set({
    notificationId: ref.key,
    title: title,
    message: message,
    tokenId: tokenId,
    queueId: queueId,
    status: status,
    isRead: false,
    timestamp: admin.database.ServerValue.TIMESTAMP
  });
}

exports.joinQueue = functions.https.onCall(async function(data, context) {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "Please sign in first.");
  }

  const uid = context.auth.uid;
  const queueId = clean(data && data.queueId);
  if (!queueId) {
    throw new functions.https.HttpsError("invalid-argument", "queueId is required.");
  }

  await requireCustomer(uid);

  const lockRef = db.ref("QueueJoinLocks/" + uid);
  const now = Date.now();
  const lock = await lockRef.transaction(function(current) {
    if (current && Number(current.expiresAt || 0) > now) return;
    return { expiresAt: now + 30000 };
  });

  if (!lock.committed) {
    throw new functions.https.HttpsError("resource-exhausted", "A join request is already being processed.");
  }

  try {
    const existing = await findActiveToken(uid);
    if (existing) {
      if (existing.queueId !== queueId) {
        throw new functions.https.HttpsError("failed-precondition", "You already have an active token in another queue.");
      }
      return {
        tokenId: existing.tokenId,
        tokenNumber: String(existing.tokenNumber),
        queueId: queueId,
        status: existing.status,
        alreadyJoined: true
      };
    }

    const queueRef = db.ref("Queues/" + queueId);
    const queueSnap = await queueRef.once("value");
    if (!queueSnap.exists()) {
      throw new functions.https.HttpsError("not-found", "Queue not found.");
    }
    if (!queueIsOpen(queueSnap.val() || {})) {
      throw new functions.https.HttpsError("failed-precondition", "This queue is paused or closed.");
    }

    const tokenRef = db.ref("Tokens").push();
    const tokenId = tokenRef.key;
    const createdAt = Date.now();
    const result = { value: null };

    const tx = await queueRef.transaction(function(queue) {
      if (!queue) return;
      if (!queueIsOpen(queue)) return;

      const nodes = queue.linkedTokens || {};
      const number = Number(queue.lastTokenNumber || 0) + 1;
      const tokenNumber = String(number);
      const node = {
        tokenId: tokenId,
        queueId: queueId,
        userId: uid,
        tokenNumber: tokenNumber,
        status: "Waiting",
        createdAt: createdAt,
        nextTokenId: null
      };

      const tailId = queue.tailTokenId || null;
      if (tailId && nodes[tailId]) {
        nodes[tailId].nextTokenId = tokenId;
      } else {
        queue.headTokenId = tokenId;
      }

      nodes[tokenId] = node;
      queue.linkedTokens = nodes;
      queue.tailTokenId = tokenId;
      queue.lastTokenNumber = number;
      result.value = { tokenNumber: tokenNumber, node: node };
      return queue;
    });

    if (!tx.committed || !result.value) {
      throw new functions.https.HttpsError("aborted", "Queue changed or closed. Please try again.");
    }

    const node = result.value.node;
    const queueData = tx.snapshot.val() || {};
    const mirror = {
      tokenId: tokenId,
      queueId: queueId,
      userId: uid,
      tokenNumber: node.tokenNumber,
      status: "Waiting",
      createdAt: createdAt,
      serviceName: clean(data.serviceName || queueData.serviceName || queueData.service),
      organizationName: clean(data.queueName || queueData.name || queueData.queueName)
    };

    const updates = {};
    updates["Tokens/" + tokenId] = mirror;
    updates["UserTokens/" + uid + "/" + tokenId] = mirror;
    await db.ref().update(updates);
    await notify(uid, "Queue joined", "Your token " + node.tokenNumber + " has been created.", tokenId, queueId, "Waiting");

    return {
      tokenId: tokenId,
      tokenNumber: node.tokenNumber,
      queueId: queueId,
      status: "Waiting",
      alreadyJoined: false
    };
  } finally {
    await lockRef.remove();
  }
});

exports.cancelQueueToken = functions.https.onCall(async function(data, context) {
  if (!context.auth) {
    throw new functions.https.HttpsError("unauthenticated", "Please sign in first.");
  }

  const uid = context.auth.uid;
  const queueId = clean(data && data.queueId);
  const tokenId = clean(data && data.tokenId);
  if (!queueId || !tokenId) {
    throw new functions.https.HttpsError("invalid-argument", "queueId and tokenId are required.");
  }

  const tokenSnap = await db.ref("Tokens/" + tokenId).once("value");
  if (!tokenSnap.exists() || clean(tokenSnap.child("userId").val()) !== uid ||
      clean(tokenSnap.child("queueId").val()) !== queueId) {
    throw new functions.https.HttpsError("permission-denied", "Token does not belong to this account.");
  }

  const queueRef = db.ref("Queues/" + queueId);
  const tx = await queueRef.transaction(function(queue) {
    if (!queue || !queue.linkedTokens) return;
    const nodes = queue.linkedTokens;
    const target = nodes[tokenId];
    if (!target || target.userId !== uid || !["Waiting", "Pending", "Next"].includes(target.status)) return;

    let previousId = null;
    let cursorId = queue.headTokenId || null;
    let safety = 0;
    while (cursorId && cursorId !== tokenId && safety < 10000) {
      const cursor = nodes[cursorId];
      if (!cursor) break;
      previousId = cursorId;
      cursorId = cursor.nextTokenId || null;
      safety++;
    }
    if (cursorId !== tokenId) return;

    const nextId = target.nextTokenId || null;
    if (previousId) nodes[previousId].nextTokenId = nextId;
    else queue.headTokenId = nextId;

    if (queue.tailTokenId === tokenId) queue.tailTokenId = previousId;
    target.status = "Cancelled";
    target.cancelledAt = Date.now();
    target.nextTokenId = null;
    nodes[tokenId] = target;
    queue.linkedTokens = nodes;
    return queue;
  });

  if (!tx.committed) {
    throw new functions.https.HttpsError("failed-precondition", "This token cannot be cancelled or is no longer in the active queue.");
  }

  const updates = {};
  updates["Tokens/" + tokenId + "/status"] = "Cancelled";
  updates["Tokens/" + tokenId + "/cancelledAt"] = Date.now();
  updates["UserTokens/" + uid + "/" + tokenId + "/status"] = "Cancelled";
  updates["UserTokens/" + uid + "/" + tokenId + "/cancelledAt"] = Date.now();
  await db.ref().update(updates);
  await notify(uid, "Token cancelled", "Your token " + clean(tokenSnap.child("tokenNumber").val()) + " was cancelled.", tokenId, queueId, "Cancelled");

  return { success: true, tokenId: tokenId, status: "Cancelled" };
});


async function requireActiveAdmin(uid) {
  const snap = await db.ref("Admin/" + uid + "/active").once("value");
  if (snap.val() !== true) {
    throw new functions.https.HttpsError("permission-denied", "An active admin account is required.");
  }
}

async function changeHeadToken(queueId, action, adminUid) {
  const queueRef = db.ref("Queues/" + queueId);
  const txResult = { token: null, nextTokenId: null };

  const tx = await queueRef.transaction(function(queue) {
    if (!queue || !queue.linkedTokens) return;
    const nodes = queue.linkedTokens;
    const headId = queue.headTokenId || null;
    if (!headId || !nodes[headId]) return;

    const head = nodes[headId];
    if (action === "serve") {
      if (head.status !== "Waiting" && head.status !== "Pending" && head.status !== "Next") return;
      head.status = "Serving";
      head.servedAt = Date.now();
      nodes[headId] = head;
      txResult.token = Object.assign({}, head);
      txResult.nextTokenId = head.nextTokenId || null;
      queue.linkedTokens = nodes;
      return queue;
    }

    if (head.status !== "Serving" && head.status !== "Waiting" &&
        head.status !== "Pending" && head.status !== "Next") return;

    const nextId = head.nextTokenId || null;
    head.status = action === "complete" ? "Served" : "Skipped";
    head.completedAt = Date.now();
    head.processedBy = adminUid;
    head.nextTokenId = null;
    nodes[headId] = head;
    queue.headTokenId = nextId;

    if (!nextId) queue.tailTokenId = null;
    queue.linkedTokens = nodes;
    txResult.token = Object.assign({}, head);
    txResult.nextTokenId = nextId;
    return queue;
  });

  if (!tx.committed || !txResult.token) {
    throw new functions.https.HttpsError("failed-precondition", "There is no eligible token at the front of this queue.");
  }

  const token = txResult.token;
  const status = token.status;
  const updates = {};
  updates["Tokens/" + token.tokenId + "/status"] = status;
  updates["Tokens/" + token.tokenId + "/processedAt"] = Date.now();
  updates["UserTokens/" + token.userId + "/" + token.tokenId + "/status"] = status;
  updates["UserTokens/" + token.userId + "/" + token.tokenId + "/processedAt"] = Date.now();
  await db.ref().update(updates);

  let title = "Queue update";
  let message = "Your token " + token.tokenNumber + " status is " + status + ".";
  if (action === "serve") {
    title = "It's your turn";
    message = "Token " + token.tokenNumber + " is now being served. Please proceed.";
  } else if (action === "complete") {
    title = "Service completed";
    message = "Your service for token " + token.tokenNumber + " is complete.";
  } else if (action === "skip") {
    title = "Token skipped";
    message = "Token " + token.tokenNumber + " was skipped by the service desk.";
  }
  await notify(token.userId, title, message, token.tokenId, queueId, status);

  return {
    tokenId: token.tokenId,
    tokenNumber: token.tokenNumber,
    status: status,
    nextTokenId: txResult.nextTokenId
  };
}

exports.adminServeNext = functions.https.onCall(async function(data, context) {
  if (!context.auth) throw new functions.https.HttpsError("unauthenticated", "Please sign in first.");
  const queueId = clean(data && data.queueId);
  if (!queueId) throw new functions.https.HttpsError("invalid-argument", "queueId is required.");
  await requireActiveAdmin(context.auth.uid);
  return changeHeadToken(queueId, "serve", context.auth.uid);
});

exports.adminCompleteCurrent = functions.https.onCall(async function(data, context) {
  if (!context.auth) throw new functions.https.HttpsError("unauthenticated", "Please sign in first.");
  const queueId = clean(data && data.queueId);
  if (!queueId) throw new functions.https.HttpsError("invalid-argument", "queueId is required.");
  await requireActiveAdmin(context.auth.uid);
  return changeHeadToken(queueId, "complete", context.auth.uid);
});

exports.adminSkipCurrent = functions.https.onCall(async function(data, context) {
  if (!context.auth) throw new functions.https.HttpsError("unauthenticated", "Please sign in first.");
  const queueId = clean(data && data.queueId);
  if (!queueId) throw new functions.https.HttpsError("invalid-argument", "queueId is required.");
  await requireActiveAdmin(context.auth.uid);
  return changeHeadToken(queueId, "skip", context.auth.uid);
});
