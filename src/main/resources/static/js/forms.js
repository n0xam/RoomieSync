document.querySelectorAll('form').forEach(form=>form.addEventListener('submit',event=>{
 if(event.defaultPrevented) return;
 const start=form.querySelector('input[name="start"]');
 const end=form.querySelector('input[name="end"]');
 if(start && end && end.value < start.value) {
  event.preventDefault();end.setCustomValidity('Paskutinė diena negali būti ankstesnė už pirmą.');end.reportValidity();return;
 }
 const participants=form.querySelectorAll('input[name="participants"]');
 if(participants.length && !Array.from(participants).some(input=>input.checked)){
  event.preventDefault();participants[0].setCustomValidity('Pasirinkite bent vieną dalyvį');participants[0].reportValidity();return;
 }
 form.querySelectorAll('button').forEach(button=>button.disabled=true);
}));
document.querySelectorAll('input[name="participants"]').forEach(input=>input.addEventListener('change',()=>document.querySelectorAll('input[name="participants"]').forEach(other=>other.setCustomValidity(''))));
window.addEventListener('pageshow',()=>document.querySelectorAll('button').forEach(button=>button.disabled=false));


document.querySelectorAll('input[type="date"]').forEach(input=>input.addEventListener('input',()=>input.setCustomValidity('')));
