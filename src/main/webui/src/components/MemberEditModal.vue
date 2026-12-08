<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { CheckCircle2, Loader2, Search, Trash2, X } from 'lucide-vue-next'
import { api, ApiError } from '../services/api'
import type { GitLabMember, Member, MemberUpdatePayload } from '../types/api'

const props = defineProps<{
  member: Member | null
}>()

const emit = defineEmits<{
  (e: 'close'): void
  (e: 'saved', member: Member): void
}>()

const firstname = ref('')
const name = ref('')
const city = ref('')
const gitlabUsername = ref('')
const resolvedGitLab = ref<GitLabMember | null>(null)

const lookingUpGitLab = ref(false)
const gitlabLookupMessage = ref<string | null>(null)
const gitlabLookupError = ref(false)

const saving = ref(false)
const saveError = ref<string | null>(null)

watch(
  () => props.member,
  (m) => {
    if (!m) {
      return
    }
    firstname.value = m.firstname ?? ''
    name.value = m.name ?? ''
    city.value = m.city ?? ''
    gitlabUsername.value = m.gitlabAccount?.username ?? ''
    resolvedGitLab.value = m.gitlabAccount ?? null
    gitlabLookupMessage.value = null
    gitlabLookupError.value = false
    saveError.value = null
  },
  { immediate: true },
)

function handleKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && props.member && !saving.value) {
    emit('close')
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown)
})

async function lookupGitLabUser(): Promise<void> {
  const username = gitlabUsername.value.trim()
  if (!username) {
    resolvedGitLab.value = null
    gitlabLookupMessage.value = 'Enter a GitLab username to look up.'
    gitlabLookupError.value = true
    return
  }

  lookingUpGitLab.value = true
  gitlabLookupMessage.value = null
  gitlabLookupError.value = false

  try {
    const user = await api.getGitLabUser(username)
    if (user) {
      resolvedGitLab.value = user
      gitlabUsername.value = user.username
      gitlabLookupMessage.value = `Found GitLab user @${user.username} (${user.name})`
      gitlabLookupError.value = false
    } else {
      gitlabLookupMessage.value = `No GitLab user found for "${username}".`
      gitlabLookupError.value = true
    }
  } catch (err) {
    gitlabLookupMessage.value =
      err instanceof ApiError ? err.message : 'Failed to look up GitLab user.'
    gitlabLookupError.value = true
  } finally {
    lookingUpGitLab.value = false
  }
}

function clearGitLabAccount(): void {
  resolvedGitLab.value = null
  gitlabUsername.value = ''
  gitlabLookupMessage.value = 'GitLab account unlinked (save to apply).'
  gitlabLookupError.value = false
}

async function handleSubmit(): Promise<void> {
  if (!props.member) {
    return
  }

  saving.value = true
  saveError.value = null

  const payload: MemberUpdatePayload = {
    firstname: firstname.value.trim() || null,
    name: name.value.trim() || null,
    city: city.value.trim() || null,
    gitlabAccount: resolvedGitLab.value,
  }

  try {
    const updated = await api.updateMember(props.member.id, payload)
    emit('saved', updated)
  } catch (err) {
    saveError.value = err instanceof ApiError ? err.message : 'Failed to update member.'
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div
    v-if="member"
    class="modal-backdrop"
    role="dialog"
    aria-modal="true"
    aria-labelledby="edit-member-title"
    @click.self="!saving && emit('close')"
  >
    <div class="modal-card">
      <div class="modal-header">
        <div>
          <h3 id="edit-member-title" class="modal-title">Edit Member</h3>
          <p class="modal-subtitle">
            GitHub: <strong>@{{ member.gitHubAccount?.login ?? 'unknown' }}</strong>
          </p>
        </div>
        <button
          type="button"
          class="icon-btn"
          aria-label="Close modal"
          :disabled="saving"
          @click="emit('close')"
        >
          <X :size="18" />
        </button>
      </div>

      <form class="modal-body" @submit.prevent="handleSubmit">
        <div class="form-grid">
          <label class="field">
            <span class="field-label">Firstname</span>
            <input v-model="firstname" type="text" class="input" placeholder="e.g. Jean" />
          </label>

          <label class="field">
            <span class="field-label">Name</span>
            <input v-model="name" type="text" class="input" placeholder="e.g. Dupont" />
          </label>
        </div>

        <label class="field">
          <span class="field-label">City</span>
          <input v-model="city" type="text" class="input" placeholder="e.g. Paris" />
        </label>

        <div class="field">
          <span class="field-label">GitLab Account</span>
          <div class="gitlab-lookup-row">
            <input
              v-model="gitlabUsername"
              type="text"
              class="input gitlab-input"
              placeholder="GitLab username"
              @keydown.enter.prevent="lookupGitLabUser"
            />
            <button
              type="button"
              class="btn btn-secondary"
              :disabled="lookingUpGitLab"
              @click="lookupGitLabUser"
            >
              <Loader2 v-if="lookingUpGitLab" :size="15" class="spin" />
              <Search v-else :size="15" />
              <span>Lookup</span>
            </button>
            <button
              v-if="resolvedGitLab"
              type="button"
              class="btn btn-secondary"
              title="Unlink GitLab account"
              @click="clearGitLabAccount"
            >
              <Trash2 :size="15" />
            </button>
          </div>

          <div v-if="resolvedGitLab" class="gitlab-preview">
            <img
              v-if="resolvedGitLab.avatar_url"
              :src="resolvedGitLab.avatar_url"
              :alt="resolvedGitLab.username"
              class="gitlab-avatar"
            />
            <div class="gitlab-preview-info">
              <span class="gitlab-preview-name">
                <CheckCircle2 :size="14" class="text-success" />
                {{ resolvedGitLab.name || resolvedGitLab.username }}
              </span>
              <span class="gitlab-preview-handle">@{{ resolvedGitLab.username }}</span>
            </div>
          </div>

          <p
            v-if="gitlabLookupMessage"
            class="field-hint"
            :class="{ 'is-error': gitlabLookupError }"
          >
            {{ gitlabLookupMessage }}
          </p>
        </div>

        <p v-if="saveError" class="alert-error">
          {{ saveError }}
        </p>

        <div class="modal-footer">
          <button
            type="button"
            class="btn btn-secondary"
            :disabled="saving"
            @click="emit('close')"
          >
            Cancel
          </button>
          <button type="submit" class="btn btn-primary" :disabled="saving">
            <Loader2 v-if="saving" :size="15" class="spin" />
            <span>{{ saving ? 'Saving...' : 'Save changes' }}</span>
          </button>
        </div>
      </form>
    </div>
  </div>
</template>

<style scoped>
.modal-backdrop {
  position: fixed;
  inset: 0;
  z-index: 50;
  background-color: rgba(15, 23, 42, 0.55);
  backdrop-filter: blur(2px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
}

.modal-card {
  width: 100%;
  max-width: 520px;
  background-color: var(--bg-card);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-md);
  overflow: hidden;
}

.modal-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 18px 20px;
  border-bottom: 1px solid var(--border-color);
}

.modal-title {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
  color: var(--text-primary);
}

.modal-subtitle {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--text-muted);
}

.icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: var(--radius-sm);
  border: 1px solid transparent;
  background: transparent;
  color: var(--text-muted);
  cursor: pointer;
}

.icon-btn:hover:not(:disabled) {
  background-color: var(--bg-subtle);
  color: var(--text-primary);
}

.modal-body {
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.field-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-secondary);
}

.gitlab-lookup-row {
  display: flex;
  gap: 8px;
}

.gitlab-input {
  flex: 1;
  min-width: 0;
}

.gitlab-preview {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: var(--radius-sm);
  background-color: var(--bg-subtle);
  border: 1px solid var(--border-color);
}

.gitlab-avatar {
  width: 32px;
  height: 32px;
  border-radius: var(--radius-pill);
  object-fit: cover;
}

.gitlab-preview-info {
  display: flex;
  flex-direction: column;
}

.gitlab-preview-name {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
  font-size: 13px;
  color: var(--text-primary);
}

.gitlab-preview-handle {
  font-size: 12px;
  color: var(--text-muted);
}

.text-success {
  color: #16a34a;
}

.field-hint {
  margin: 0;
  font-size: 12px;
  color: var(--text-muted);
}

.field-hint.is-error {
  color: var(--zenika-red);
}

.alert-error {
  margin: 0;
  padding: 10px 12px;
  border-radius: var(--radius-sm);
  background-color: var(--zenika-red-soft);
  color: var(--zenika-red);
  font-size: 13px;
  font-weight: 500;
}

.modal-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 4px;
}

.spin {
  animation: spin 1s linear infinite;
}

@keyframes spin {
  from {
    transform: rotate(0deg);
  }
  to {
    transform: rotate(360deg);
  }
}

@media (max-width: 540px) {
  .form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
