import { ref, onBeforeUnmount } from "vue";

export function useSaveFeedback() {
  const succeeded = ref(false);
  let timer: ReturnType<typeof setTimeout> | undefined;
  function reset() {
    clearTimeout(timer);
    succeeded.value = false;
  }
  function success() {
    reset();
    succeeded.value = true;
    timer = setTimeout(() => {
      succeeded.value = false;
    }, 2200);
  }
  onBeforeUnmount(reset);
  return { succeeded, success, reset };
}
